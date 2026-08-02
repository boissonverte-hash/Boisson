"""Fan out to every source, deduplicate, prefilter, rank."""

from __future__ import annotations

import logging
import re
from concurrent.futures import ThreadPoolExecutor
from functools import lru_cache

from ..config import NewsConfig
from ..models import NewsItem, utcnow
from ..storage import Storage
from .base import NewsSource

log = logging.getLogger(__name__)

# Words that make a headline worth spending model tokens on when the operator has
# not supplied their own keyword list. Deliberately broad — the model does the
# real filtering, this only trims obvious noise.
DEFAULT_SIGNAL_WORDS = {
    "acquisition", "merger", "buyout", "takeover", "stake", "ipo", "spinoff",
    "earnings", "guidance", "profit", "loss", "revenue", "outlook", "forecast",
    "upgrade", "downgrade", "price target", "beats", "misses",
    "fda", "approval", "trial", "phase 3", "phase iii", "drug", "vaccine", "remedy",
    "breakthrough", "patent", "recall", "lawsuit", "investigation", "probe", "fine",
    "sanction", "tariff", "embargo", "export controls", "ban", "strike", "war",
    "ceasefire", "attack", "invasion", "opec", "oil", "gas", "supply", "shortage",
    "fed", "ecb", "rate", "inflation", "cpi", "ppi", "jobs", "payrolls", "gdp",
    "stimulus", "default", "downgrade", "yield", "recession",
    "bitcoin", "ethereum", "crypto", "etf", "sec", "halving", "hack", "exploit",
    "stablecoin", "regulation", "listing", "delisting", "bankruptcy", "chapter 11",
    "resigns", "steps down", "ceo", "layoffs", "contract", "order", "deal",
    "chips", "semiconductor", "ai", "data center", "cloud",
}


@lru_cache(maxsize=32)
def _matcher(words: tuple[str, ...]) -> re.Pattern[str] | None:
    """Word-boundary matcher.

    Substring matching is not usable here: "award" contains "war", "certain"
    contains "ai", "cloudy" contains "cloud". Boundaries keep the prefilter from
    forwarding pure noise to the model.
    """
    if not words:
        return None
    alternation = "|".join(re.escape(w.strip().lower()) for w in words if w.strip())
    if not alternation:
        return None
    return re.compile(rf"(?<!\w)(?:{alternation})(?!\w)")


_DEFAULT_MATCHER = _matcher(tuple(sorted(DEFAULT_SIGNAL_WORDS)))


class NewsAggregator:
    def __init__(self, sources: list[NewsSource], config: NewsConfig, storage: Storage) -> None:
        self.sources = sources
        self.config = config
        self.storage = storage

    def _fetch_all(self) -> list[NewsItem]:
        if not self.sources:
            return []
        with ThreadPoolExecutor(max_workers=len(self.sources)) as pool:
            futures = [
                pool.submit(src.fetch, self.config.max_age_minutes) for src in self.sources
            ]
            items: list[NewsItem] = []
            for src, future in zip(self.sources, futures):
                try:
                    items.extend(future.result())
                except Exception as exc:
                    log.warning("source %s failed: %s", src.name, exc)
        return items

    def _relevant(self, item: NewsItem) -> bool:
        blob = f"{item.headline} {item.summary}".lower()

        blocked = _matcher(tuple(self.config.blocklist_keywords))
        if blocked is not None and blocked.search(blob):
            return False
        if item.symbols:
            # Already tagged with tickers by the provider — always worth a look.
            return True
        custom = _matcher(tuple(self.config.keywords))
        matcher = custom if custom is not None else _DEFAULT_MATCHER
        return bool(matcher and matcher.search(blob))

    def collect(self) -> list[NewsItem]:
        """Fresh, unseen, relevant items — newest first, capped for the model."""
        raw = self._fetch_all()

        # Deduplicate inside this batch first (the same story often hits several feeds).
        by_uid: dict[str, NewsItem] = {}
        for item in raw:
            by_uid.setdefault(item.uid, item)

        unseen_uids = self.storage.filter_unseen(by_uid.keys())
        fresh = [by_uid[uid] for uid in unseen_uids]

        # Record everything we pulled, relevant or not, so noise is never re-examined.
        self.storage.mark_seen(fresh)

        now = utcnow()
        relevant = [
            item
            for item in fresh
            if item.age_minutes(now) <= self.config.max_age_minutes and self._relevant(item)
        ]
        relevant.sort(key=lambda i: i.published_at, reverse=True)
        capped = relevant[: self.config.max_items_per_cycle]
        log.info(
            "news: %d fetched / %d new / %d relevant / %d sent to model",
            len(by_uid), len(fresh), len(relevant), len(capped),
        )
        return capped
