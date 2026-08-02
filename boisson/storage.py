"""SQLite persistence: news dedup, decision log, managed positions, equity history.

Everything the agent needs to survive a restart lives here.
"""

from __future__ import annotations

import json
import sqlite3
import threading
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Iterable

from .models import AssetClass, ManagedPosition, Side, utcnow

_SCHEMA = """
CREATE TABLE IF NOT EXISTS seen_news (
    uid          TEXT PRIMARY KEY,
    source       TEXT NOT NULL,
    headline     TEXT NOT NULL,
    url          TEXT,
    published_at TEXT,
    seen_at      TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_seen_news_seen_at ON seen_news(seen_at);

CREATE TABLE IF NOT EXISTS decisions (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    ts         TEXT NOT NULL,
    symbol     TEXT NOT NULL,
    action     TEXT NOT NULL,
    confidence REAL NOT NULL,
    executed   INTEGER NOT NULL,
    reason     TEXT,
    thesis     TEXT,
    payload    TEXT
);
CREATE INDEX IF NOT EXISTS idx_decisions_ts ON decisions(ts);
CREATE INDEX IF NOT EXISTS idx_decisions_symbol ON decisions(symbol);

CREATE TABLE IF NOT EXISTS managed_positions (
    symbol          TEXT PRIMARY KEY,
    asset_class     TEXT NOT NULL,
    side            TEXT NOT NULL,
    qty             REAL NOT NULL,
    entry_price     REAL NOT NULL,
    stop_loss       REAL NOT NULL,
    take_profit     REAL NOT NULL,
    opened_at       TEXT NOT NULL,
    thesis          TEXT,
    broker_managed  INTEGER NOT NULL DEFAULT 0,
    peak_price      REAL NOT NULL DEFAULT 0,
    breakeven_armed INTEGER NOT NULL DEFAULT 0,
    order_id        TEXT
);

CREATE TABLE IF NOT EXISTS trades (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    ts           TEXT NOT NULL,
    symbol       TEXT NOT NULL,
    side         TEXT NOT NULL,
    event        TEXT NOT NULL,
    qty          REAL NOT NULL,
    price        REAL NOT NULL,
    pnl          REAL,
    reason       TEXT
);
CREATE INDEX IF NOT EXISTS idx_trades_ts ON trades(ts);

CREATE TABLE IF NOT EXISTS equity_snapshots (
    ts     TEXT PRIMARY KEY,
    day    TEXT NOT NULL,
    equity REAL NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_equity_day ON equity_snapshots(day);

CREATE TABLE IF NOT EXISTS kv (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);
"""


class Storage:
    def __init__(self, path: str | Path) -> None:
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = threading.Lock()
        self._conn = sqlite3.connect(str(self.path), check_same_thread=False)
        self._conn.row_factory = sqlite3.Row
        self._conn.execute("PRAGMA journal_mode=WAL")
        self._conn.executescript(_SCHEMA)
        self._conn.commit()

    def close(self) -> None:
        with self._lock:
            self._conn.close()

    # ---------------------------------------------------------------- news

    def filter_unseen(self, uids: Iterable[str]) -> set[str]:
        """Return the subset of uids we have never processed."""
        uids = list(uids)
        if not uids:
            return set()
        with self._lock:
            placeholders = ",".join("?" * len(uids))
            rows = self._conn.execute(
                f"SELECT uid FROM seen_news WHERE uid IN ({placeholders})", uids
            ).fetchall()
        known = {r["uid"] for r in rows}
        return {u for u in uids if u not in known}

    def mark_seen(self, items: Iterable[Any]) -> None:
        now = utcnow().isoformat()
        rows = [
            (
                item.uid,
                item.source,
                item.headline,
                item.url,
                item.published_at.isoformat(),
                now,
            )
            for item in items
        ]
        if not rows:
            return
        with self._lock:
            self._conn.executemany(
                "INSERT OR IGNORE INTO seen_news (uid, source, headline, url, published_at, seen_at)"
                " VALUES (?, ?, ?, ?, ?, ?)",
                rows,
            )
            self._conn.commit()

    def prune_news(self, older_than_days: int = 14) -> int:
        cutoff = (utcnow() - timedelta(days=older_than_days)).isoformat()
        with self._lock:
            cur = self._conn.execute("DELETE FROM seen_news WHERE seen_at < ?", (cutoff,))
            self._conn.commit()
            return cur.rowcount

    # ----------------------------------------------------------- decisions

    def log_decision(
        self,
        symbol: str,
        action: str,
        confidence: float,
        executed: bool,
        reason: str = "",
        thesis: str = "",
        payload: dict[str, Any] | None = None,
    ) -> None:
        with self._lock:
            self._conn.execute(
                "INSERT INTO decisions (ts, symbol, action, confidence, executed, reason, thesis, payload)"
                " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    utcnow().isoformat(),
                    symbol,
                    action,
                    float(confidence),
                    int(executed),
                    reason,
                    thesis,
                    json.dumps(payload or {}, default=str),
                ),
            )
            self._conn.commit()

    def recent_decisions(self, limit: int = 25) -> list[dict[str, Any]]:
        with self._lock:
            rows = self._conn.execute(
                "SELECT * FROM decisions ORDER BY id DESC LIMIT ?", (limit,)
            ).fetchall()
        return [dict(r) for r in rows]

    def last_entry_time(self, symbol: str) -> datetime | None:
        """When we last actually opened a position in this symbol."""
        with self._lock:
            row = self._conn.execute(
                "SELECT ts FROM trades WHERE symbol = ? AND event = 'open' ORDER BY id DESC LIMIT 1",
                (symbol,),
            ).fetchone()
        return datetime.fromisoformat(row["ts"]) if row else None

    # ---------------------------------------------------- managed positions

    def upsert_position(self, pos: ManagedPosition) -> None:
        """Insert, or update everything except `opened_at`.

        The open time is deliberately immutable: this runs on every trailing-stop
        tick, and overwriting it there would keep resetting the holding-time clock
        so `max_holding_hours` could never fire.
        """
        with self._lock:
            self._conn.execute(
                "INSERT INTO managed_positions (symbol, asset_class, side, qty, entry_price,"
                " stop_loss, take_profit, opened_at, thesis, broker_managed, peak_price,"
                " breakeven_armed, order_id)"
                " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                " ON CONFLICT(symbol) DO UPDATE SET qty=excluded.qty, entry_price=excluded.entry_price,"
                " stop_loss=excluded.stop_loss, take_profit=excluded.take_profit,"
                " thesis=excluded.thesis, broker_managed=excluded.broker_managed,"
                " peak_price=excluded.peak_price, breakeven_armed=excluded.breakeven_armed,"
                " order_id=excluded.order_id",
                (
                    pos.symbol,
                    pos.asset_class.value,
                    pos.side.value,
                    pos.qty,
                    pos.entry_price,
                    pos.stop_loss,
                    pos.take_profit,
                    pos.opened_at.isoformat(),
                    pos.thesis,
                    int(pos.broker_managed),
                    pos.peak_price,
                    int(pos.breakeven_armed),
                    pos.order_id,
                ),
            )
            self._conn.commit()

    def get_positions(self) -> dict[str, ManagedPosition]:
        with self._lock:
            rows = self._conn.execute("SELECT * FROM managed_positions").fetchall()
        out: dict[str, ManagedPosition] = {}
        for r in rows:
            out[r["symbol"]] = ManagedPosition(
                symbol=r["symbol"],
                asset_class=AssetClass(r["asset_class"]),
                side=Side(r["side"]),
                qty=r["qty"],
                entry_price=r["entry_price"],
                stop_loss=r["stop_loss"],
                take_profit=r["take_profit"],
                opened_at=datetime.fromisoformat(r["opened_at"]),
                thesis=r["thesis"] or "",
                broker_managed=bool(r["broker_managed"]),
                peak_price=r["peak_price"],
                breakeven_armed=bool(r["breakeven_armed"]),
                order_id=r["order_id"] or "",
            )
        return out

    def delete_position(self, symbol: str) -> None:
        with self._lock:
            self._conn.execute("DELETE FROM managed_positions WHERE symbol = ?", (symbol,))
            self._conn.commit()

    # -------------------------------------------------------------- trades

    def log_trade(
        self,
        symbol: str,
        side: str,
        event: str,
        qty: float,
        price: float,
        pnl: float | None = None,
        reason: str = "",
    ) -> None:
        with self._lock:
            self._conn.execute(
                "INSERT INTO trades (ts, symbol, side, event, qty, price, pnl, reason)"
                " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                (utcnow().isoformat(), symbol, side, event, qty, price, pnl, reason),
            )
            self._conn.commit()

    def recent_trades(self, limit: int = 25) -> list[dict[str, Any]]:
        with self._lock:
            rows = self._conn.execute(
                "SELECT * FROM trades ORDER BY id DESC LIMIT ?", (limit,)
            ).fetchall()
        return [dict(r) for r in rows]

    def realised_pnl_today(self) -> float:
        day = utcnow().strftime("%Y-%m-%d")
        with self._lock:
            row = self._conn.execute(
                "SELECT COALESCE(SUM(pnl), 0) AS total FROM trades"
                " WHERE event = 'close' AND substr(ts, 1, 10) = ?",
                (day,),
            ).fetchone()
        return float(row["total"] or 0.0)

    def realised_pnl_total(self) -> float:
        with self._lock:
            row = self._conn.execute(
                "SELECT COALESCE(SUM(pnl), 0) AS total FROM trades WHERE event = 'close'"
            ).fetchone()
        return float(row["total"] or 0.0)

    # -------------------------------------------------------------- equity

    def record_equity(self, equity: float, when: datetime | None = None) -> None:
        when = when or utcnow()
        with self._lock:
            self._conn.execute(
                "INSERT OR REPLACE INTO equity_snapshots (ts, day, equity) VALUES (?, ?, ?)",
                (when.isoformat(), when.strftime("%Y-%m-%d"), float(equity)),
            )
            self._conn.commit()

    def day_open_equity(self, equity_now: float) -> float:
        """First equity snapshot of the current UTC day, seeding it if absent."""
        day = utcnow().strftime("%Y-%m-%d")
        with self._lock:
            row = self._conn.execute(
                "SELECT equity FROM equity_snapshots WHERE day = ? ORDER BY ts ASC LIMIT 1",
                (day,),
            ).fetchone()
        if row:
            return float(row["equity"])
        self.record_equity(equity_now)
        return equity_now

    def equity_curve(self, limit: int = 200) -> list[tuple[datetime, float]]:
        with self._lock:
            rows = self._conn.execute(
                "SELECT ts, equity FROM equity_snapshots ORDER BY ts DESC LIMIT ?", (limit,)
            ).fetchall()
        return [(datetime.fromisoformat(r["ts"]), float(r["equity"])) for r in reversed(rows)]

    # ------------------------------------------------------------------ kv

    def set_kv(self, key: str, value: str) -> None:
        with self._lock:
            self._conn.execute(
                "INSERT OR REPLACE INTO kv (key, value) VALUES (?, ?)", (key, value)
            )
            self._conn.commit()

    def get_kv(self, key: str, default: str | None = None) -> str | None:
        with self._lock:
            row = self._conn.execute("SELECT value FROM kv WHERE key = ?", (key,)).fetchone()
        return row["value"] if row else default
