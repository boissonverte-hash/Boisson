from __future__ import annotations

from datetime import timedelta

import pytest

from boisson.config import NewsConfig
from boisson.models import AssetClass, ManagedPosition, NewsItem, Side, utcnow
from boisson.news.aggregator import NewsAggregator
from boisson.news.base import NewsSource


def item(headline: str, url: str = "", minutes_ago: float = 1, **kw) -> NewsItem:
    return NewsItem(
        source=kw.pop("source", "test"),
        headline=headline,
        url=url or f"https://example.com/{abs(hash(headline))}",
        published_at=utcnow() - timedelta(minutes=minutes_ago),
        **kw,
    )


# ------------------------------------------------------------------ storage


def test_news_dedup_across_calls(storage):
    a, b = item("FDA approves drug"), item("OPEC cuts output")
    unseen = storage.filter_unseen([a.uid, b.uid])
    assert unseen == {a.uid, b.uid}

    storage.mark_seen([a, b])
    assert storage.filter_unseen([a.uid, b.uid]) == set()

    c = item("New story")
    assert storage.filter_unseen([a.uid, c.uid]) == {c.uid}


def test_uid_is_stable_and_url_based(storage):
    first = NewsItem("a", "Headline one", "https://x.com/1", utcnow())
    same_url = NewsItem("b", "Headline rewritten by another desk", "https://x.com/1", utcnow())
    assert first.uid == same_url.uid  # same story syndicated twice

    other = NewsItem("a", "Headline one", "https://x.com/2", utcnow())
    assert first.uid != other.uid


def test_position_roundtrip_and_delete(storage):
    pos = ManagedPosition(
        symbol="BTC/USD",
        asset_class=AssetClass.CRYPTO,
        side=Side.LONG,
        qty=0.0123,
        entry_price=68000.0,
        stop_loss=65000.0,
        take_profit=74000.0,
        opened_at=utcnow(),
        thesis="ETF inflows",
        peak_price=68000.0,
    )
    storage.upsert_position(pos)

    loaded = storage.get_positions()["BTC/USD"]
    assert loaded.qty == pytest.approx(0.0123)
    assert loaded.asset_class is AssetClass.CRYPTO
    assert loaded.thesis == "ETF inflows"

    pos.stop_loss = 68000.0
    pos.breakeven_armed = True
    storage.upsert_position(pos)
    reloaded = storage.get_positions()["BTC/USD"]
    assert reloaded.stop_loss == pytest.approx(68000.0)
    assert reloaded.breakeven_armed is True

    storage.delete_position("BTC/USD")
    assert storage.get_positions() == {}


def test_realised_pnl_sums_only_closes(storage):
    storage.log_trade("A", "long", "open", 1, 100.0)
    storage.log_trade("A", "long", "close", 1, 110.0, pnl=10.0)
    storage.log_trade("B", "long", "close", 1, 90.0, pnl=-4.0)
    assert storage.realised_pnl_total() == pytest.approx(6.0)
    assert storage.realised_pnl_today() == pytest.approx(6.0)


def test_day_open_equity_seeds_once(storage):
    assert storage.day_open_equity(1000.0) == pytest.approx(1000.0)
    storage.record_equity(1200.0)
    assert storage.day_open_equity(1200.0) == pytest.approx(1000.0)


# --------------------------------------------------------------- aggregator


class StubSource(NewsSource):
    name = "stub"

    def __init__(self, items):
        self.items = items

    def fetch(self, max_age_minutes):
        return list(self.items)


class BrokenSource(NewsSource):
    name = "broken"

    def fetch(self, max_age_minutes):
        raise RuntimeError("feed exploded")


def test_aggregator_filters_dedups_and_survives_a_broken_source(storage):
    items = [
        item("FDA approves Pfizer remedy for rare disease"),
        item("Local bakery wins county award"),  # no signal word — dropped
        item("OPEC announces surprise oil output cut"),
    ]
    duplicate = item("FDA approves Pfizer remedy for rare disease", url=items[0].url)

    config = NewsConfig(max_age_minutes=180, max_items_per_cycle=10)
    agg = NewsAggregator([StubSource(items + [duplicate]), BrokenSource()], config, storage)

    first = agg.collect()
    headlines = {i.headline for i in first}
    assert "FDA approves Pfizer remedy for rare disease" in headlines
    assert "OPEC announces surprise oil output cut" in headlines
    assert "Local bakery wins county award" not in headlines
    assert len(first) == 2

    # Second pass: everything already seen, nothing re-emitted.
    assert agg.collect() == []


def test_aggregator_drops_stale_items(storage):
    config = NewsConfig(max_age_minutes=30)
    agg = NewsAggregator([StubSource([item("FDA approves drug", minutes_ago=120)])], config, storage)
    assert agg.collect() == []


def test_tagged_symbols_bypass_keyword_filter(storage):
    tagged = item("Company reports something unremarkable", symbols=["PFE"])
    agg = NewsAggregator([StubSource([tagged])], NewsConfig(), storage)
    assert len(agg.collect()) == 1


def test_blocklist_wins(storage):
    config = NewsConfig(blocklist_keywords=["sponsored"])
    blocked = item("Sponsored: this crypto ETF will moon", symbols=["BTC"])
    agg = NewsAggregator([StubSource([blocked])], config, storage)
    assert agg.collect() == []


def test_custom_keywords_replace_defaults(storage):
    config = NewsConfig(keywords=["uranium"])
    agg = NewsAggregator(
        [StubSource([item("Uranium supply squeeze deepens"), item("FDA approves drug")])],
        config,
        storage,
    )
    assert [i.headline for i in agg.collect()] == ["Uranium supply squeeze deepens"]


def test_cycle_cap_keeps_newest(storage):
    config = NewsConfig(max_items_per_cycle=2)
    items = [item(f"FDA approves drug number {n}", minutes_ago=n) for n in range(1, 6)]
    agg = NewsAggregator([StubSource(items)], config, storage)
    collected = agg.collect()
    assert len(collected) == 2
    assert collected[0].headline.endswith("1")
    assert collected[1].headline.endswith("2")
