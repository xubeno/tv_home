/* GPL-3.0-only. Television frontend for the pinned Clash Meta backend. */
package com.github.kr328.clash

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ProxyGroup
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.core.util.trafficDownload
import com.github.kr328.clash.core.util.trafficUpload
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.service.model.AccessControlMode
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.service.util.pendingDir
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.*
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import org.json.JSONObject

/** The only public activities accept a section name, never a start/stop/configuration command. */
open class TvNetworkActivity : Activity(), CoroutineScope by MainScope() {
    protected open val quickMode = false
    private enum class Section(val title: String) {
        STATUS("网络状态"), GROUPS("线路选择"), PROFILES("订阅管理"), SETTINGS("更多设置")
    }
    private lateinit var ui: TvUi
    private lateinit var root: android.widget.FrameLayout
    private var body: LinearLayout? = null
    private var currentNav: View? = null
    private var firstControl: View? = null
    private var section = Section.STATUS
    private var profileDetail: UUID? = null
    private var editing = false
    private var draftName = "电视订阅"
    private var draftUrl = ""
    private var draftInterval = 86400000L
    private var profiles = emptyList<Profile>()
    private var groups = linkedMapOf<String, ProxyGroup>()
    private var running = false
    private var mode: TunnelState.Mode? = null
    private var visible = false
    private var busy = false
    private var initialized = false
    private var operationLabel = ""
    private var refreshJob: Job? = null
    private var pulseJob: Job? = null
    private var picker: Dialog? = null
    private var speedValue: TextView? = null
    private var connectionValue: TextView? = null
    private var notice: TextView? = null
    private val active: Profile? get() = profiles.firstOrNull { it.active }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = TvUi(this)
        section = runCatching { Section.valueOf(savedInstanceState?.getString("section") ?: intent.getStringExtra("section") ?: "STATUS") }.getOrDefault(Section.STATUS)
        profileDetail = savedInstanceState?.getString("profile")?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        window.setBackgroundDrawableResource(android.R.color.transparent)
        render()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("section")?.let { value ->
            runCatching { Section.valueOf(value) }.getOrNull()?.let {
                section = it; profileDetail = null; editing = false
            }
        }
        render(); refresh()
    }
    override fun onStart() {
        super.onStart(); visible = true
        refresh()
        pulseJob = launch {
            while (isActive && visible) {
                delay(1200)
                val live = withContext(Dispatchers.IO) { StatusClient(this@TvNetworkActivity).currentProfile() != null }
                if (live != running && !busy) refresh()
                if (live) runCatching {
                    val traffic = withTimeout(2500) { withClash { queryTrafficNow() } }
                    speedValue?.text = "↓ ${traffic.trafficDownload()}/s   ↑ ${traffic.trafficUpload()}/s"
                }
                val pending = File(filesDir, "tv-pending-import.yaml")
                if (pending.exists() && !busy && initialized) importPrivatePending(pending)
                val subscription = File(filesDir, "tv-pending-subscription.json")
                if (subscription.exists() && !busy && initialized) importPrivateSubscription(subscription)
            }
        }
    }
    override fun onStop() {
        visible = false; pulseJob?.cancel(); refreshJob?.cancel()
        super.onStop()
    }
    override fun onDestroy() {
        picker?.dismiss(); cancel(); super.onDestroy()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("section", section.name)
        profileDetail?.let { outState.putString("profile", it.toString()) }
        super.onSaveInstanceState(outState)
    }
    private fun refresh(preferred: String? = null) {
        if (!visible || refreshJob?.isActive == true) return
        refreshJob = launch {
            try {
                fetch()
                initialized = true
                render(preferred)
                val pending = File(filesDir, "tv-pending-import.yaml")
                if (pending.exists() && !busy) importPrivatePending(pending)
                val subscription = File(filesDir, "tv-pending-subscription.json")
                if (subscription.exists() && !busy) importPrivateSubscription(subscription)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { initialized = true; notice?.text = "暂时无法读取网络服务，请重新打开" }
        }
    }
    private suspend fun fetch() = withTimeout(15000) {
        profiles = withProfile { queryAll() }
        running = withContext(Dispatchers.IO) { StatusClient(this@TvNetworkActivity).currentProfile() != null }
        val fresh = linkedMapOf<String, ProxyGroup>()
        withClash {
            mode = if (running) queryTunnelState().mode else queryOverride(Clash.OverrideSlot.Persist).mode
            if (running) queryProxyGroupNames(false).forEach { name ->
                if (name != "GLOBAL" || mode == TunnelState.Mode.Global) fresh[name] = queryProxyGroup(name, ProxySort.Default)
            }
        }
        groups = fresh
    }
    private fun operation(label: String, work: suspend () -> Unit) {
        if (busy) return
        busy = true; operationLabel = label; notice?.text = label
        launch {
            try { work(); fetch() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message("操作未完成，请检查配置和网络后重试") }
            finally {
                busy = false; operationLabel = ""
                if (visible) render()
            }
        }
    }
    private fun message(text: String) {
        notice?.text = text
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }
    private fun focusKey(): String? = root.findFocus()?.tag as? String
    private fun findTag(view: View, key: String): View? {
        if (view.tag == key) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findTag(view.getChildAt(i), key)?.let { return it }
        return null
    }
    private fun render(preferred: String? = null) {
        val focus = preferred ?: if (::root.isInitialized) focusKey() else null
        speedValue = null; connectionValue = null; notice = null; firstControl = null
        root = android.widget.FrameLayout(this)
        if (quickMode) renderQuick() else renderFull()
        setContentView(root)
        root.post { (focus?.let { findTag(root, it) } ?: if (quickMode) firstControl else currentNav)?.requestFocus() }
    }
    private fun add(parent: LinearLayout, label: String, value: String = "", detail: String = "", key: String = label,
                    chevron: Boolean = false, checked: Boolean = false, delay: Int? = null,
                    small: Boolean = false, black: Boolean = false, action: (() -> Unit)? = null): TvUi.Row {
        val row = ui.row(label, value, detail, key, chevron, checked, delay, small, if (black) Color.BLACK else ui.card, action)
        ui.add(parent, row)
        if (action != null && firstControl == null) firstControl = row.view
        row.view.setOnKeyListener { _, code, event ->
            if (!quickMode && code == KeyEvent.KEYCODE_DPAD_LEFT && event.action == KeyEvent.ACTION_DOWN) {
                currentNav?.requestFocus(); true
            } else false
        }
        return row
    }
    private fun section(parent: LinearLayout, title: String): LinearLayout {
        ui.heading(parent, title)
        return ui.group(parent)
    }
    private fun renderFull() {
        root.setBackgroundColor(ui.bg)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(ui.dp(52), ui.dp(40), ui.dp(72), ui.dp(30)); clipChildren = false
        }
        root.addView(layout, android.widget.FrameLayout.LayoutParams(-1, -1))
        val nav = ui.column()
        layout.addView(nav, LinearLayout.LayoutParams(ui.dp(275), -1))
        Section.values().forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; isFocusable = true; isFocusableInTouchMode = true
                tag = "nav:${item.name}"; setPadding(ui.dp(26), 0, ui.dp(16), 0)
                background = ui.rounded(if (section == item) ui.card else Color.TRANSPARENT)
            }
            row.addView(ImageView(this).apply { setImageDrawable(TvIcon(index, ui.muted)) }, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))
            row.addView(ui.text(item.title, 20f), LinearLayout.LayoutParams(-2, -1).apply { marginStart = ui.dp(20) })
            nav.addView(row, LinearLayout.LayoutParams(-1, ui.dp(58)).apply { bottomMargin = ui.dp(0) })
            row.setOnFocusChangeListener { _, focused ->
                row.background = ui.rounded(if (focused) ui.blue else if (section == item) ui.card else Color.TRANSPARENT)
                if (focused && section != item) root.post {
                    if (row.hasFocus() && !editing && profileDetail == null) { section = item; render("nav:${item.name}") }
                }
            }
            row.setOnClickListener { section = item; profileDetail = null; editing = false; render(); root.post { firstControl?.requestFocus() } }
            row.setOnKeyListener { _, code, event ->
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT && event.action == KeyEvent.ACTION_DOWN) { firstControl?.requestFocus(); true } else false
            }
            if (section == item) currentNav = row
        }
        val right = ui.column()
        layout.addView(right, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = ui.dp(72) })
        val title = if (editing) if (profileDetail == null) "添加订阅" else "编辑订阅" else profileDetail?.let { "订阅详情" } ?: section.title
        right.addView(ui.text(title, 22f).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, ui.dp(58)))
        val scroll = ScrollView(this).apply {
            isFillViewport = false; clipToPadding = false; clipChildren = false
            setPadding(ui.dp(7), 0, ui.dp(7), ui.dp(8))
        }
        right.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val content = ui.column(); body = content
        scroll.addView(content, android.widget.FrameLayout.LayoutParams(-1, -2))
        notice = ui.text(if (busy) operationLabel else "", 13f, ui.muted)
        if (editing) renderEditor(content)
        else if (profileDetail != null) renderProfileDetail(content)
        else when (section) {
            Section.STATUS -> renderStatus(content)
            Section.GROUPS -> renderGroups(content)
            Section.PROFILES -> renderProfiles(content)
            Section.SETTINGS -> renderSettings(content)
        }
        content.addView(notice, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
    }
    private fun renderStatus(parent: LinearLayout) {
        val status = section(parent, "连接状态")
        connectionValue = add(status, "VPN 连接", if (running) "已连接" else "未连接").value.apply { setTextColor(if (running) ui.green else ui.muted) }
        val group = quickGroup()
        add(status, "当前线路", group?.let { resolved(it) ?: "未选择" } ?: "连接后显示", chevron = true) {
            section = Section.GROUPS; render()
        }
        val information = section(parent, "网络信息")
        add(information, "代理模式", modeLabel(mode))
        speedValue = add(information, "实时网速", if (running) "读取中…" else "—").value
        val actions = section(parent, "操作")
        add(actions, "检测连接", chevron = true) { diagnostics() }
        add(actions, if (running) "断开连接" else "连接", chevron = false) { toggleConnection() }
        if (active == null) add(section(parent, "配置"), "添加订阅或导入配置", chevron = true) { openFull(Section.PROFILES) }
    }
    private fun quickGroup(): String? {
        val key = "tv_quick_${active?.uuid ?: "none"}"
        val selected = TvWakeSupport.prefs(this).getString(key, "")
        return selected?.takeIf { groups.containsKey(it) } ?: groups.entries.firstOrNull { TvPolicy.selectable(it.value.type) }?.key ?: groups.keys.firstOrNull()
    }
    private fun resolved(name: String): String? = TvPolicy.resolvedLeaf(name, groups.mapValues { it.value.now })
    private fun leafDelay(name: String): Int = groups.values.asSequence().flatMap { it.proxies.asSequence() }.firstOrNull { !it.isGroup && it.name == name }?.delay ?: 0
    private fun renderGroups(parent: LinearLayout) {
        if (groups.isEmpty()) {
            add(section(parent, "策略分组"), if (active == null) "先导入订阅或配置" else "连接后读取分组", key = "groups-empty") { if (active == null) openFull(Section.PROFILES) else toggleConnection() }
            return
        }
        ui.heading(parent, "策略分组")
        groups.forEach { (name, group) ->
            val row = ui.row(name, group.now.ifBlank { "未选择" }, TvPolicy.groupType(group.type), "group:$name", chevron = true) { showGroup(name) }
            ui.add(parent, row, 6)
            if (firstControl == null) firstControl = row.view
            row.view.setOnKeyListener { _, code, event ->
                if (code == KeyEvent.KEYCODE_DPAD_LEFT && event.action == KeyEvent.ACTION_DOWN) { currentNav?.requestFocus(); true } else false
            }
        }
        add(section(parent, "检测"), "重新测速", chevron = true) { quickGroup()?.let { speedTest(it) } }
    }
    private fun showGroup(name: String, returnTo: String? = null) {
        val group = groups[name] ?: return
        if (group.proxies.isEmpty()) { message("这个分组暂无可用候选项"); return }
        picker?.dismiss()
        val choices = group.proxies.map { proxy ->
            TvUi.Choice(proxy.name, if (proxy.isGroup) "分组" else "", group.now == proxy.name,
                if (proxy.isGroup) null else proxy.delay,
                select = {
                    if (!TvPolicy.selectable(group.type)) message("此分组按${TvPolicy.groupType(group.type)}策略运行")
                    else operation("正在切换…") {
                        check(withClash { patchSelector(name, proxy.name) })
                    }
                },
                longSelect = if (proxy.isGroup) ({ showGroup(proxy.name, name) }) else ({ speedTest(name) }))
        }
        val dialog = ui.picker(choices) { picker = null }
        if (returnTo != null) dialog.setOnCancelListener { root.post { showGroup(returnTo) } }
        dialog.setOnKeyListener { _, code, event ->
            if (code == KeyEvent.KEYCODE_MENU && event.action == KeyEvent.ACTION_UP) { dialog.dismiss(); speedTest(name); true } else false
        }
        picker = dialog
    }
    private fun speedTest(name: String) = operation("正在测速，完成后更新延迟…") {
        withTimeout(120000) { withClash { healthCheck(name) } }
    }
    private fun renderProfiles(parent: LinearLayout) {
        val list = section(parent, "订阅列表")
        if (profiles.isEmpty()) add(list, "尚未导入订阅或配置", "")
        profiles.forEach { p ->
            val description = (if (p.type == Profile.Type.File) "本地配置" else "订阅地址") +
                if (p.updatedAt > 0) " · " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(p.updatedAt)) else " · 尚未完成导入"
            add(list, p.name, if (p.active) "使用中" else "", description, "profile:${p.uuid}", chevron = true) {
                profileDetail = p.uuid; render()
            }.value.apply { if (p.active) setTextColor(ui.green) }
        }
        val actions = section(parent, "管理")
        add(actions, "添加订阅", chevron = true) { editing = true; profileDetail = null; draftName = "电视订阅"; draftUrl = ""; draftInterval = 86400000L; render() }
        add(actions, "从文件导入", chevron = true) { chooseFile() }
        val selected = active
        add(actions, "自动更新", selected?.takeIf { it.type != Profile.Type.File }?.let { intervalLabel(it.interval) } ?: "文件配置不自动更新",
            chevron = selected != null && selected.type != Profile.Type.File,
            action = if (selected != null && selected.type != Profile.Type.File) ({ chooseInterval(selected) }) else null)
    }
    private fun renderProfileDetail(parent: LinearLayout) {
        val p = profiles.firstOrNull { it.uuid == profileDetail }
        if (p == null) { profileDetail = null; renderProfiles(parent); return }
        val info = section(parent, p.name)
        add(info, "配置类型", if (p.type == Profile.Type.File) "本地文件" else "订阅地址")
        add(info, "当前状态", if (p.active) "使用中" else "未启用")
        if (p.type != Profile.Type.File) add(info, "自动更新", intervalLabel(p.interval), chevron = true) { chooseInterval(p) }
        val actions = section(parent, "操作")
        if (!p.active) add(actions, "使用此配置", chevron = true) { operation("正在切换配置…") { withProfile { setActive(p) } } }
        if (p.type != Profile.Type.File) {
            add(actions, "立即更新", chevron = true) { operation("正在更新订阅…") { withProfile { patch(p.uuid, p.name, p.source, p.interval, p.ageSecretKey); commit(p.uuid) } } }
            add(actions, "编辑订阅", chevron = true) { draftName = p.name; draftUrl = p.source; draftInterval = p.interval; editing = true; render() }
        }
        add(actions, "删除配置", chevron = true) {
            AlertDialog.Builder(this).setTitle("删除“${p.name}”？").setMessage("删除后需要重新导入。")
                .setNegativeButton("取消", null).setPositiveButton("删除") { _, _ ->
                    operation("正在删除…") {
                        if (p.active && running) { TvWakeSupport.requested(this@TvNetworkActivity, false); stopClashService() }
                        withProfile { delete(p.uuid) }; profileDetail = null
                    }
                }.show()
        }
    }
    private fun renderEditor(parent: LinearLayout) {
        val inputs = section(parent, "订阅信息")
        add(inputs, "名称", draftName, chevron = true) { input("订阅名称", draftName, false) { draftName = it.trim().take(80); render("名称") } }
        add(inputs, "订阅地址", if (draftUrl.isBlank()) "点击填写" else "已填写", chevron = true) {
            input("Clash / Mihomo 订阅地址", draftUrl, true) { draftUrl = it.trim(); render("订阅地址") }
        }
        add(inputs, "自动更新", intervalLabel(draftInterval), chevron = true) { intervalPicker { draftInterval = it; render("自动更新") } }
        add(section(parent, "保存"), "保存并导入", chevron = true) {
            if (draftName.isBlank()) message("请填写订阅名称")
            else if (!TvPolicy.validSubscription(draftUrl)) message("请填写完整的 http 或 https 订阅地址")
            else operation("正在下载并校验配置…") {
                val uuid = profileDetail ?: withProfile { create(Profile.Type.Url, draftName, draftUrl) }
                try {
                    withProfile { patch(uuid, draftName, draftUrl, draftInterval, null); commit(uuid) }
                    disableController()
                    if (active == null) withProfile { queryByUUID(uuid)?.let { setActive(it) } }
                    editing = false; profileDetail = null; draftUrl = ""
                } catch (e: Exception) {
                    if (profileDetail == null) withContext(NonCancellable) { withProfile { release(uuid) } }
                    throw e
                }
            }
        }
    }
    private fun input(title: String, initial: String, url: Boolean, saved: (String) -> Unit) {
        val field = EditText(this).apply {
            setText(initial); setTextColor(ui.white); textSize = 18f; setSelectAllOnFocus(true)
            inputType = if (url) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI else InputType.TYPE_CLASS_TEXT
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            maxLines = if (url) 4 else 1
        }
        val holder = ui.column().apply { setPadding(ui.dp(24), ui.dp(10), ui.dp(24), ui.dp(10)); addView(field) }
        AlertDialog.Builder(this).setTitle(title).setView(holder).setNegativeButton("取消", null)
            .setPositiveButton("确定") { _, _ -> saved(field.text.toString()) }.show()
    }
    private fun intervalLabel(value: Long) = when {
        value <= 0 -> "关闭"; value < 3600000 -> "每 ${value / 60000} 分钟"
        value == 86400000L -> "每天"; else -> "每 ${value / 3600000} 小时"
    }
    private fun intervalPicker(selected: (Long) -> Unit) {
        picker = ui.picker(listOf(0L, 3600000L, 21600000L, 86400000L, 172800000L).map { interval ->
            TvUi.Choice(intervalLabel(interval), select = { selected(interval) })
        }) { picker = null }
    }
    private fun chooseInterval(p: Profile) = intervalPicker { interval ->
        operation("正在保存更新周期…") { withProfile { patch(p.uuid, p.name, p.source, interval, p.ageSecretKey); commit(p.uuid) } }
    }
    private fun modeLabel(value: TunnelState.Mode?) = when (value) {
        TunnelState.Mode.Rule -> "规则模式"; TunnelState.Mode.Global -> "全局模式"
        TunnelState.Mode.Direct -> "直连模式"; TunnelState.Mode.Script -> "脚本模式"; null -> "随配置"
    }
    private fun renderSettings(parent: LinearLayout) {
        add(section(parent, "代理方式"), "代理模式", modeLabel(mode), chevron = true) {
            picker = ui.picker(listOf(TunnelState.Mode.Rule, TunnelState.Mode.Global, TunnelState.Mode.Direct).map { item ->
                TvUi.Choice(modeLabel(item), checked = mode == item, select = {
                    operation("正在切换模式…") { withClash { val config = queryOverride(Clash.OverrideSlot.Persist); config.mode = item; patchOverride(Clash.OverrideSlot.Persist, config) } }
                })
            }) { picker = null }
        }
        val behavior = section(parent, "连接行为")
        val resume = TvWakeSupport.prefs(this).getBoolean("tv_resume_on_wake", true)
        add(behavior, "待机后重连", if (resume) "开启" else "关闭") {
            TvWakeSupport.prefs(this).edit().putBoolean("tv_resume_on_wake", !resume).apply(); render("待机后重连")
        }
        val bypass = ServiceStore(this).bypassPrivateNetwork
        add(behavior, "局域网直连", if (bypass) "开启" else "关闭") {
            operation("正在应用网络设置…") { ServiceStore(this@TvNetworkActivity).bypassPrivateNetwork = !bypass; restartIfRunning() }
        }
        val tools = section(parent, "工具")
        add(tools, "应用分流", chevron = true) { showApps() }
        add(tools, "连接检测", chevron = true) { diagnostics() }
    }
    private fun showApps() {
        picker = ui.picker(listOf(
            TvUi.Choice("所有应用使用 VPN", checked = ServiceStore(this).accessControlMode == AccessControlMode.AcceptAll, select = { changeAccess(AccessControlMode.AcceptAll) }),
            TvUi.Choice("仅选中的应用使用 VPN", checked = ServiceStore(this).accessControlMode == AccessControlMode.AcceptSelected, select = { changeAccess(AccessControlMode.AcceptSelected); showAppSelection() }),
            TvUi.Choice("选中的应用不使用 VPN", checked = ServiceStore(this).accessControlMode == AccessControlMode.DenySelected, select = { changeAccess(AccessControlMode.DenySelected); showAppSelection() })
        )) { picker = null }
    }
    private fun changeAccess(value: AccessControlMode) {
        ServiceStore(this).accessControlMode = value
        if (running) message("应用分流已保存，重新连接后生效")
    }
    private fun showAppSelection() {
        operation("正在读取应用…") {
            val apps = withContext(Dispatchers.IO) {
                packageManager.getInstalledApplications(0).filter { it.packageName != packageName }
                    .map { it.packageName to it.loadLabel(packageManager).toString() }.sortedBy { it.second }
            }
            val selected = ServiceStore(this@TvNetworkActivity).accessControlPackages
            picker = ui.picker(apps.map { (pkg, label) ->
                TvUi.Choice(label, if (pkg in selected) "已选择" else "", checked = pkg in selected, select = {
                    val store = ServiceStore(this@TvNetworkActivity)
                    store.accessControlPackages = store.accessControlPackages.toMutableSet().apply { if (!add(pkg)) remove(pkg) }
                    showAppSelection()
                })
            }) { picker = null }
        }
    }
    private fun diagnostics() = operation("正在检测连接…") {
        val results = withContext(Dispatchers.IO) {
            listOf("Google" to "https://www.google.com/generate_204", "YouTube" to "https://www.youtube.com/generate_204").map { (label, address) ->
                var connection: HttpURLConnection? = null
                val started = android.os.SystemClock.elapsedRealtime()
                try {
                    connection = URL(address).openConnection() as HttpURLConnection
                    connection.connectTimeout = 8000; connection.readTimeout = 8000; connection.requestMethod = "HEAD"
                    "$label：HTTP ${connection.responseCode} · ${android.os.SystemClock.elapsedRealtime() - started} ms"
                } catch (_: Exception) { "$label：未连通" } finally { connection?.disconnect() }
            }
        }
        AlertDialog.Builder(this@TvNetworkActivity).setTitle("连接检测").setMessage(results.joinToString("\n\n") + "\n\n此检测验证网络响应，实际播放需在影音应用中确认。")
            .setPositiveButton("返回", null).show()
    }
    private fun openFull(target: Section) {
        if (quickMode) startActivity(Intent(this, TvNetworkActivity::class.java).putExtra("section", target.name))
        else { section = target; profileDetail = null; editing = false; render() }
    }
    private fun toggleConnection() {
        if (running) operation("正在断开…") { TvWakeSupport.requested(this@TvNetworkActivity, false); stopClashService() }
        else if (active == null) { message("先添加订阅或导入配置"); openFull(Section.PROFILES) }
        else operation("正在连接…") { startConnection() }
    }
    private fun startConnection() {
        UiStore(this).enableVpn = true
        val request = startClashService()
        if (request == null) TvWakeSupport.requested(this, true)
        else @Suppress("DEPRECATION") startActivityForResult(request, 401)
    }
    private suspend fun restartIfRunning() {
        if (!running) return
        val p = TvWakeSupport.prefs(this)
        p.edit().putBoolean("tv_restart", true).apply()
        try {
            stopClashService()
            withTimeout(5000) {
                while (withContext(Dispatchers.IO) { StatusClient(this@TvNetworkActivity).currentProfile() != null }) delay(120)
            }
            startConnection()
        } finally { p.edit().putBoolean("tv_restart", false).apply() }
    }
    private fun chooseFile() {
        @Suppress("DEPRECATION")
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 402)
    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 401 && resultCode == RESULT_OK) { startConnection(); refresh() }
        if (requestCode == 402 && resultCode == RESULT_OK) data?.data?.let { uri ->
            operation("正在导入并校验配置…") { importFile("本地配置") { requireNotNull(contentResolver.openInputStream(uri)) } }
        }
    }
    private fun importPrivatePending(file: File) = operation("正在校验电视配置…") {
        withContext(NonCancellable) {
            try {
                importFile("电视配置") { file.inputStream() }
                check(file.delete())
                TvWakeSupport.prefs(this@TvNetworkActivity).edit().putBoolean("tv_private_import_passed", true)
                    .putBoolean("tv_private_import_failed", false).apply()
            } catch (e: Exception) {
                file.renameTo(File(filesDir, "tv-rejected-import.yaml"))
                TvWakeSupport.prefs(this@TvNetworkActivity).edit().putBoolean("tv_private_import_failed", true).apply()
                throw e
            }
        }
    }
    private fun importPrivateSubscription(file: File) = operation("正在下载并校验订阅…") {
        withContext(NonCancellable) {
            var uuid: UUID? = null
            try {
                val spec = withContext(Dispatchers.IO) { JSONObject(file.readText()) }
                val source = spec.getString("url").trim()
                val name = spec.optString("name", "电视订阅").trim().take(80)
                val interval = spec.optLong("interval", 86400000L).coerceIn(0L, 604800000L)
                require(name.isNotBlank() && TvPolicy.validSubscription(source))
                val created = withProfile { create(Profile.Type.Url, name, source) }
                uuid = created
                withProfile { patch(created, name, source, interval, null); commit(created) }
                disableController()
                withProfile { queryByUUID(created)?.let { setActive(it) } }
                check(file.delete())
                TvWakeSupport.prefs(this@TvNetworkActivity).edit().putBoolean("tv_private_subscription_passed", true)
                    .putBoolean("tv_private_subscription_failed", false).apply()
            } catch (e: Exception) {
                uuid?.let { withProfile { release(it) } }
                file.renameTo(File(filesDir, "tv-rejected-subscription.json"))
                TvWakeSupport.prefs(this@TvNetworkActivity).edit().putBoolean("tv_private_subscription_failed", true).apply()
                throw e
            }
        }
    }
    private suspend fun importFile(name: String, input: () -> InputStream) {
        val uuid = withProfile { create(Profile.Type.File, name) }
        try {
            withContext(Dispatchers.IO) {
                val dest = pendingDir.resolve(uuid.toString()).resolve("config.yaml")
                input().use { source -> dest.outputStream().use { target ->
                    val buffer = ByteArray(32768); var total = 0
                    while (true) { val n = source.read(buffer); if (n < 0) break; total += n; require(total <= 8 * 1024 * 1024); target.write(buffer, 0, n) }
                    require(total > 0)
                } }
            }
            withProfile { commit(uuid); if (queryActive() == null) queryByUUID(uuid)?.let { setActive(it) } }
            disableController()
        } catch (e: Exception) {
            withContext(NonCancellable) { withProfile { release(uuid) } }
            throw e
        }
    }
    private suspend fun disableController() = withClash {
        // TV controls use the private Binder API, never a shared unauthenticated controller.
        val config = queryOverride(Clash.OverrideSlot.Persist)
        config.externalController = ""; config.externalControllerTLS = ""; config.allowLan = false
        patchOverride(Clash.OverrideSlot.Persist, config)
    }
    private fun renderQuick() {
        root.setBackgroundColor(0x99000000.toInt())
        root.setOnClickListener { finish() }
        val panel = ui.column().apply {
            background = ui.rounded(0xff242526.toInt(), 24)
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12)); isClickable = true
            clipChildren = true; clipToPadding = true
        }
        root.addView(panel, android.widget.FrameLayout.LayoutParams(ui.dp(244), -2, Gravity.RIGHT or Gravity.TOP).apply {
            rightMargin = ui.dp(18); topMargin = ui.dp(70)
        })
        panel.addView(ui.text("网络", 21f), LinearLayout.LayoutParams(-1, ui.dp(27)))
        panel.addView(ui.text(if (running) "●  已连接" else "●  未连接", 13f, if (running) ui.green else ui.muted), LinearLayout.LayoutParams(-1, ui.dp(24)))
        val groupName = quickGroup()
        val group = groupName?.let { groups[it] }
        val card = ui.column().apply { background = ui.rounded(Color.BLACK, 16); setPadding(0, ui.dp(6), 0, ui.dp(7)) }
        panel.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(7) })
        card.addView(ui.text("快捷分组", 11f, ui.muted).apply { setPadding(ui.dp(12), 0, 0, 0) }, LinearLayout.LayoutParams(-1, ui.dp(17)))
        val leaf = groupName?.let { resolved(it) }
        val path = listOfNotNull(group?.now, leaf?.takeIf { it != group?.now }).joinToString(" → ")
        add(card, groupName ?: if (active == null) "尚未导入配置" else "连接后选择分组", detail = path,
            key = "quick-group", chevron = groupName != null, small = true, black = true) {
            if (groups.isEmpty()) openFull(if (active == null) Section.PROFILES else Section.GROUPS)
            else chooseQuickGroup()
        }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(ui.dp(6), ui.dp(4), ui.dp(6), 0) }
        val all = ui.row(if (active == null) "添加订阅" else "全部分组", key = "quick-all", small = true) { openFull(if (active == null) Section.PROFILES else Section.GROUPS) }
        val connect = ui.row(if (running) "断开" else "连接", key = "quick-connect", small = true) { toggleConnection() }
        actions.addView(all.view, LinearLayout.LayoutParams(0, ui.dp(32), 1.55f).apply { marginEnd = ui.dp(8) })
        actions.addView(connect.view, LinearLayout.LayoutParams(0, ui.dp(32), 1f))
        card.addView(actions)
        firstControl = all.view
        panel.addView(ui.text("组内候选项", 12f, ui.muted), LinearLayout.LayoutParams(-1, ui.dp(27)).apply { topMargin = ui.dp(3) })
        val candidates = ui.column().apply {
            background = ui.rounded(Color.BLACK, 15); clipChildren = true; clipToPadding = true
        }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true; isFillViewport = false
            clipChildren = true; clipToPadding = true
            background = ui.rounded(Color.BLACK, 15); clipToOutline = true
        }
        scroll.addView(candidates, android.widget.FrameLayout.LayoutParams(-1, -2))
        panel.addView(scroll, LinearLayout.LayoutParams(-1, ui.dp(96)))
        if (group == null) add(candidates, if (initialized) "连接后显示候选项" else "读取配置中…", small = true, black = true)
        else group.proxies.forEach { proxy ->
            val row = add(candidates, proxy.name, if (proxy.isGroup) "分组" else "", key = "candidate:${proxy.name}",
                checked = group.now == proxy.name, delay = if (proxy.isGroup) null else proxy.delay, small = true, black = true) {
                if (!TvPolicy.selectable(group.type)) showGroup(requireNotNull(groupName))
                else operation("正在切换…") { check(withClash { patchSelector(requireNotNull(groupName), proxy.name) }) }
            }
            if (proxy.isGroup) row.view.setOnLongClickListener { showGroup(proxy.name); true }
        }
        add(panel, "订阅管理", key = "quick-profiles", chevron = true, small = true) { openFull(Section.PROFILES) }.view.layoutParams = LinearLayout.LayoutParams(-1, ui.dp(34)).apply { topMargin = ui.dp(12) }
        add(panel, "更多设置", key = "quick-settings", chevron = true, small = true) { openFull(Section.SETTINGS) }.view.layoutParams = LinearLayout.LayoutParams(-1, ui.dp(34)).apply { topMargin = ui.dp(4) }
        notice = ui.text(if (busy) operationLabel else "返回关闭", 11f, ui.muted).apply { gravity = Gravity.CENTER }
        panel.addView(notice, LinearLayout.LayoutParams(-1, ui.dp(25)).apply { topMargin = ui.dp(8) })
    }
    private fun chooseQuickGroup() {
        picker = ui.picker(groups.map { (name, group) ->
            TvUi.Choice(name, TvPolicy.groupType(group.type), checked = name == quickGroup(), select = {
                TvWakeSupport.prefs(this).edit().putString("tv_quick_${active?.uuid ?: "none"}", name).apply()
                render("quick-group")
            })
        }) { picker = null }
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (quickMode) { finish(); return }
        if (editing) { editing = false; draftUrl = ""; render(); return }
        if (profileDetail != null) { profileDetail = null; render(); return }
        if (currentNav?.hasFocus() != true) { currentNav?.requestFocus(); return }
        super.onBackPressed()
    }
}

class TvQuickActivity : TvNetworkActivity() {
    override val quickMode = true
}
