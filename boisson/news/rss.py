"""RSS/Atom news source.

Any feed URL works, which is the escape hatch for social media: point it at an
X/Nitter-to-RSS bridge, a Telegram-to-RSS bridge, a Google News query feed, etc.
"""

from __future__ import annotations

import logging
import re
from calendar import timegm
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone

import feedparser

from ..models import NewsItem, utcnow
from .base import NewsSource

log = logging.getLogger(__name__)

_TAG_RE = re.compile(r"<[^>]+>")


def _strip_html(text: str) -> str:
    return _TAG_RE.sub(" ", text or "").replace("&nbsp;", " ").strip()


def _feed_name(url: str, parsed: feedparser.FeedParserDict) -> str:
    title = getattr(parsed.feed, "title", "") if hasattr(parsed, "feed") else ""
    if title:
        return str(title)[:40]
    return re.sub(r"^www\.", "", url.split("/")[2]) if "//" in url else url[:40]


class RSSSource(NewsSource):
    name = "rss"

    def __init__(self, feeds: list[str], timeout: float = 15.0, workers: int = 8) -> None:
        self.feeds = feeds
        self.timeout = timeout
        self.workers = max(1, min(workers, len(feeds) or 1))

    def _fetch_one(self, url: str, max_age_minutes: int) -> list[NewsItem]:
        items: list[NewsItem] = []
        try:
            parsed = feedparser.parse(url, agent="boisson/0.1 (+trading-agent)")
        except Exception as exc:  # network, parse, anything
            log.warning("RSS fetch failed for %s: %s", url, exc)
            return items
        if getattr(parsed, "bozo", 0) and not getattr(parsed, "entries", None):
            log.warning("RSS feed unusable: %s (%s)", url, getattr(parsed, "bozo_exception", ""))
            return items

        source_name = _feed_name(url, parsed)
        now = utcnow()
        for entry in getattr(parsed, "entries", [])[:60]:
            struct = entry.get("published_parsed") or entry.get("updated_parsed")
            if struct:
                published = datetime.fromtimestamp(timegm(struct), tz=timezone.utc)
            else:
                # No timestamp: treat as fresh so we don't silently drop it, dedup handles repeats.
                published = now
            item = NewsItem(
                source=source_name,
                headline=_strip_html(entry.get("title", "")),
                url=entry.get("link", "") or "",
                published_at=published,
                summary=_strip_html(entry.get("summary", ""))[:800],
            )
            if not item.headline:
                continue
            if item.age_minutes(now) > max_age_minutes:
                continue
            items.append(item)
        return items

    def fetch(self, max_age_minutes: int) -> list[NewsItem]:
        if not self.feeds:
            return []
        # feedparser is blocking; a small pool keeps a slow feed from stalling the cycle.
        socket_timeout_applied = _apply_socket_timeout(self.timeout)
        try:
            with ThreadPoolExecutor(max_workers=self.workers) as pool:
                results = pool.map(lambda u: self._fetch_one(u, max_age_minutes), self.feeds)
                out: list[NewsItem] = []
                for chunk in results:
                    out.extend(chunk)
        finally:
            if socket_timeout_applied is not None:
                _restore_socket_timeout(socket_timeout_applied)
        log.debug("RSS: %d items from %d feeds", len(out), len(self.feeds))
        return out


def _apply_socket_timeout(timeout: float):
    import socket

    previous = socket.getdefaulttimeout()
    socket.setdefaulttimeout(timeout)
    return (previous,)


def _restore_socket_timeout(saved) -> None:
    import socket

    socket.setdefaulttimeout(saved[0])
