"""Alpaca's news wire (Benzinga). Included with any Alpaca account, paper included.

This is the highest-signal source here: items arrive with the tickers already
attached, which removes most of the symbol-resolution guesswork.
"""

from __future__ import annotations

import logging
from datetime import timedelta

from ..models import NewsItem, utcnow
from .base import NewsSource

log = logging.getLogger(__name__)


class AlpacaNewsSource(NewsSource):
    name = "alpaca"

    def __init__(self, api_key: str, secret_key: str, symbols: list[str] | None = None) -> None:
        from alpaca.data.historical.news import NewsClient

        self._client = NewsClient(api_key=api_key, secret_key=secret_key)
        self.symbols = symbols or []

    def fetch(self, max_age_minutes: int) -> list[NewsItem]:
        from alpaca.data.requests import NewsRequest

        try:
            request = NewsRequest(
                start=utcnow() - timedelta(minutes=max_age_minutes),
                symbols=",".join(self.symbols) if self.symbols else None,
                limit=50,
                sort="desc",
                include_content=False,
                exclude_contentless=True,
            )
            response = self._client.get_news(request)
        except Exception as exc:
            log.warning("Alpaca news fetch failed: %s", exc)
            return []

        raw = getattr(response, "data", {}).get("news", []) if hasattr(response, "data") else []
        items: list[NewsItem] = []
        for entry in raw:
            headline = getattr(entry, "headline", "") or ""
            if not headline:
                continue
            items.append(
                NewsItem(
                    source="benzinga",
                    headline=headline,
                    url=getattr(entry, "url", "") or "",
                    published_at=getattr(entry, "created_at", None) or utcnow(),
                    summary=(getattr(entry, "summary", "") or "")[:800],
                    symbols=list(getattr(entry, "symbols", []) or []),
                )
            )
        log.debug("Alpaca news: %d items", len(items))
        return items
