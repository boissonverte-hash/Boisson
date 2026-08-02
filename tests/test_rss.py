"""RSS parsing, exercised against a local feed file (no network)."""

from __future__ import annotations

from email.utils import format_datetime
from datetime import timedelta

from boisson.models import utcnow
from boisson.news.rss import RSSSource

FEED_TEMPLATE = """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0">
  <channel>
    <title>Test Wire</title>
    <link>https://example.com</link>
    <item>
      <title>FDA approves Pfizer&apos;s new remedy</title>
      <link>https://example.com/fda-pfizer</link>
      <pubDate>{fresh}</pubDate>
      <description>&lt;p&gt;The regulator cleared the drug for &lt;b&gt;market&lt;/b&gt;.&lt;/p&gt;</description>
    </item>
    <item>
      <title>Old news nobody needs</title>
      <link>https://example.com/old</link>
      <pubDate>{stale}</pubDate>
      <description>Ancient</description>
    </item>
  </channel>
</rss>
"""


def write_feed(tmp_path):
    now = utcnow()
    path = tmp_path / "feed.xml"
    path.write_text(
        FEED_TEMPLATE.format(
            fresh=format_datetime(now - timedelta(minutes=5)),
            stale=format_datetime(now - timedelta(days=3)),
        )
    )
    return path


def test_rss_parses_strips_html_and_drops_stale_items(tmp_path):
    source = RSSSource([str(write_feed(tmp_path))])
    items = source.fetch(max_age_minutes=60)

    assert len(items) == 1
    item = items[0]
    assert item.headline == "FDA approves Pfizer's new remedy"
    assert item.url == "https://example.com/fda-pfizer"
    assert "<b>" not in item.summary and "market" in item.summary
    assert item.source == "Test Wire"
    assert item.age_minutes() < 60


def test_rss_survives_a_missing_feed(tmp_path):
    source = RSSSource([str(tmp_path / "does-not-exist.xml"), str(write_feed(tmp_path))])
    # One bad feed must not take the good one down with it.
    assert len(source.fetch(max_age_minutes=60)) == 1


def test_rss_with_no_feeds_is_a_no_op():
    assert RSSSource([]).fetch(max_age_minutes=60) == []
