"""Interface every news source implements."""

from __future__ import annotations

from abc import ABC, abstractmethod

from ..models import NewsItem


class NewsSource(ABC):
    name: str = "source"

    @abstractmethod
    def fetch(self, max_age_minutes: int) -> list[NewsItem]:
        """Return recent items. Implementations must never raise; log and return []."""
        raise NotImplementedError
