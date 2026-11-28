"""Build a local TV catalogue from public Douban listings; no login or playback URLs.

The catalogue and downloaded artwork belong in private device files, not the source export.
"""
import argparse
import concurrent.futures
import datetime
import json
from pathlib import Path
import re
import urllib.parse
import urllib.request

HEADERS = {'User-Agent': 'Mozilla/5.0', 'Referer': 'https://m.douban.com/'}


def read_url(url, limit=2 * 1024 * 1024):
    request = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(request, timeout=20) as response:
        data = response.read(limit + 1)
    if len(data) > limit:
        raise ValueError('Response exceeds the catalogue size limit')
    return data


def read_json(url):
    return json.loads(read_url(url))


def artwork(url, path):
    parsed = urllib.parse.urlparse(url)
    if parsed.scheme != 'https' or not (parsed.hostname or '').endswith('.doubanio.com'):
        return False
    try:
        data = read_url(url, 5 * 1024 * 1024)
        if not data.startswith(b'\xff\xd8'):
            return False
        temp = path.with_suffix('.tmp')
        temp.write_bytes(data)
        temp.replace(path)
        return True
    except (OSError, ValueError):
        return False


def build(output, count):
    output.mkdir(parents=True, exist_ok=True)
    images = output / 'recommendations'
    images.mkdir(exist_ok=True)
    jobs = []
    for kind in ('movie', 'tv'):
        query = urllib.parse.urlencode({'type': kind, 'tag': '热门', 'sort': 'recommend',
                                       'page_limit': count, 'page_start': 0})
        listing = read_json('https://movie.douban.com/j/search_subjects?' + query)
        jobs.extend((kind, item, index) for index, item in enumerate(listing.get('subjects', [])[:count]))

    def subject(job):
        kind, item, index = job
        identity = str(item.get('id', ''))
        if not re.fullmatch(r'\d{1,12}', identity):
            return None
        detail = read_json('https://m.douban.com/rexxar/api/v2/movie/' + identity)
        poster = identity + '-poster.jpg'
        if not artwork(item.get('cover', ''), images / poster):
            return None
        hero = ''
        if index < 2:
            try:
                photos = read_json('https://m.douban.com/rexxar/api/v2/movie/' + identity + '/photos?start=0&count=8&type=S')
                for photo in photos.get('photos', []):
                    image = photo.get('image', {}).get('large', {})
                    if image.get('width', 0) >= image.get('height', 1) * 1.5:
                        name = identity + '-hero.jpg'
                        if artwork(image.get('url', ''), images / name):
                            hero = name
                            break
            except (OSError, ValueError):
                pass
        rating = detail.get('rating') or {}
        return {'id': identity, 'kind': kind, 'title': detail.get('title') or item.get('title', ''),
                'subtitle': detail.get('card_subtitle', ''), 'genres': detail.get('genres', [])[:8],
                'overview': str(detail.get('intro', ''))[:600], 'rating': str(rating.get('value', '') or ''),
                'poster': poster, 'hero': hero, 'source_url': 'https://movie.douban.com/subject/' + identity + '/'}

    items, failures = [], []
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        futures = {pool.submit(subject, job): job for job in jobs}
        for future in concurrent.futures.as_completed(futures):
            try:
                item = future.result()
                if item:
                    items.append(item)
                    print('Loaded', item['kind'], item['title'], flush=True)
            except (OSError, ValueError) as exc:
                failures.append(str(exc))
    rank = {str(job[1]['id']): index for index, job in enumerate(jobs)}
    items.sort(key=lambda item: rank[item['id']])
    if not any(x['kind'] == 'movie' for x in items) or not any(x['kind'] == 'tv' for x in items):
        raise RuntimeError('Could not load both movie and TV listings; previous catalogue preserved')
    catalogue = {'schema': 1, 'source': '豆瓣公开影视资料',
                 'updated_at': datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).isoformat(),
                 'items': items}
    target = output / 'film_catalog.json'
    temp = target.with_suffix('.tmp')
    temp.write_text(json.dumps(catalogue, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    temp.replace(target)
    print(json.dumps({'items': len(items), 'failures': len(failures), 'catalogue': str(target)}, ensure_ascii=False))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--count', type=int, default=10)
    args = parser.parse_args()
    build(args.output, max(1, min(20, args.count)))
