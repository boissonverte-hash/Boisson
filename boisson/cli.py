"""Command line interface."""

from __future__ import annotations

import argparse
import logging
import sys

from rich.console import Console
from rich.logging import RichHandler
from rich.table import Table

from .config import Config, load_config
from .engine import Engine, build_news_aggregator
from .models import utcnow
from .storage import Storage

console = Console()


def setup_logging(level: str) -> None:
    logging.basicConfig(
        level=getattr(logging, level.upper(), logging.INFO),
        format="%(message)s",
        datefmt="%H:%M:%S",
        handlers=[RichHandler(console=console, rich_tracebacks=True, show_path=False)],
    )
    logging.getLogger("httpx").setLevel(logging.WARNING)
    logging.getLogger("urllib3").setLevel(logging.WARNING)


def _confirm_live(config: Config, assume_yes: bool) -> bool:
    if config.mode != "live":
        return True
    if assume_yes:
        console.print("[bold red]LIVE MODE[/] — real money, confirmed by --yes")
        return True
    console.print(
        f"[bold red]LIVE MODE[/]: real orders on a real account, "
        f"allocation {config.allocation:.2f} {config.base_currency}."
    )
    answer = input("Type LIVE to continue: ").strip()
    return answer == "LIVE"


# --------------------------------------------------------------- commands


def cmd_run(config: Config, args: argparse.Namespace) -> int:
    config.require_secrets()
    if not _confirm_live(config, args.yes):
        console.print("aborted")
        return 1
    Engine(config).run_forever()
    return 0


def cmd_once(config: Config, args: argparse.Namespace) -> int:
    config.require_secrets()
    if not _confirm_live(config, args.yes):
        console.print("aborted")
        return 1
    engine = Engine(config)
    report = engine.run_cycle()

    console.rule(f"cycle {report.started_at:%Y-%m-%d %H:%M:%S} UTC")
    console.print(
        f"equity [bold]{report.equity:.2f}[/] | book [bold]{report.book_equity:.2f}[/]"
        f" | positions {report.open_positions} | news {report.news_seen}"
        f" | ideas {report.ideas}"
    )
    if report.market_read:
        console.print(f"[italic]{report.market_read}[/]")
    for line in report.entries:
        console.print(f"  [green]ENTRY[/] {line}")
    for line in report.exits:
        console.print(f"  [yellow]EXIT [/] {line}")
    for line in report.rejections:
        console.print(f"  [dim]skip  {line}[/]")
    for line in report.notes:
        console.print(f"  [dim]note  {line}[/]")
    if report.halted:
        console.print("[bold red]TRADING HALTED[/]")
    return 0


def cmd_status(config: Config, args: argparse.Namespace) -> int:
    from .broker import build_broker
    from .risk import RiskManager

    storage = Storage(config.db_path)
    broker = build_broker(config)
    account = broker.get_account()
    positions = broker.get_positions()
    managed = storage.get_positions()
    risk = RiskManager(config, storage)

    book = risk.book_equity(account, positions)
    day_open = storage.day_open_equity(account.equity)
    day_pnl = account.equity - day_open

    console.rule(f"boisson — mode {config.mode}")
    console.print(
        f"account equity {account.equity:.2f} | cash {account.cash:.2f}"
        f" | buying power {account.buying_power:.2f}"
    )
    console.print(
        f"book equity {book:.2f} / allocation {config.allocation:.2f}"
        f" | realised total {storage.realised_pnl_total():+.2f}"
        f" | today {day_pnl:+.2f} ({day_pnl / day_open if day_open else 0:+.2%})"
    )
    halted_day = storage.get_kv("halted_day")
    if config.halt_file.exists():
        console.print("[bold red]HALTED[/] (HALT file present)")
    elif halted_day == utcnow().strftime("%Y-%m-%d"):
        console.print("[bold red]HALTED[/] (daily loss limit hit today)")

    if not positions:
        console.print("\n[dim]no open positions[/]")
        return 0

    table = Table(title="open positions")
    for col in ("symbol", "side", "qty", "entry", "now", "P&L", "stop", "target", "held"):
        table.add_column(col)
    for p in positions:
        m = managed.get(p.symbol)
        age = f"{(utcnow() - m.opened_at).total_seconds() / 3600:.1f}h" if m else "-"
        colour = "green" if p.unrealised_pnl >= 0 else "red"
        table.add_row(
            p.symbol,
            p.side.value,
            f"{p.qty:g}",
            f"{p.entry_price:.4f}",
            f"{p.current_price:.4f}",
            f"[{colour}]{p.unrealised_pnl:+.2f} ({p.unrealised_pct:+.2%})[/]",
            f"{m.stop_loss:.4f}" if m else "-",
            f"{m.take_profit:.4f}" if m else "-",
            age,
        )
    console.print(table)
    return 0


def cmd_history(config: Config, args: argparse.Namespace) -> int:
    storage = Storage(config.db_path)

    trades = storage.recent_trades(args.limit)
    if trades:
        table = Table(title=f"last {len(trades)} trades")
        for col in ("time", "symbol", "event", "side", "qty", "price", "pnl", "reason"):
            table.add_column(col)
        for t in trades:
            pnl = t["pnl"]
            table.add_row(
                t["ts"][:19].replace("T", " "),
                t["symbol"],
                t["event"],
                t["side"],
                f"{t['qty']:g}",
                f"{t['price']:.4f}",
                f"{pnl:+.2f}" if pnl is not None else "-",
                (t["reason"] or "")[:48],
            )
        console.print(table)
    else:
        console.print("[dim]no trades yet[/]")

    decisions = storage.recent_decisions(args.limit)
    if decisions:
        table = Table(title=f"last {len(decisions)} decisions")
        for col in ("time", "symbol", "action", "conf", "done", "reason"):
            table.add_column(col)
        for d in decisions:
            table.add_row(
                d["ts"][:19].replace("T", " "),
                d["symbol"],
                d["action"],
                f"{d['confidence']:.2f}",
                "yes" if d["executed"] else "no",
                (d["reason"] or "")[:60],
            )
        console.print(table)
    return 0


def cmd_flat(config: Config, args: argparse.Namespace) -> int:
    from .broker import build_broker

    storage = Storage(config.db_path)
    broker = build_broker(config)
    positions = broker.get_positions()
    if not positions:
        console.print("nothing to close")
        return 0
    if not args.yes:
        console.print(f"about to close {len(positions)} position(s): "
                      + ", ".join(p.symbol for p in positions))
        if input("type YES to confirm: ").strip() != "YES":
            console.print("aborted")
            return 1
    for p in positions:
        result = broker.close_position(p.symbol, p.asset_class)
        managed = storage.get_positions().get(p.symbol)
        price = result.price or p.current_price
        pnl = None
        if managed:
            pnl = (price - managed.entry_price) * managed.qty
            if managed.side.value == "short":
                pnl = -pnl
        storage.log_trade(p.symbol, p.side.value, "close", p.qty, price, pnl, "manual flat")
        storage.delete_position(p.symbol)
        console.print(f"{p.symbol}: {'closed' if result.ok else result.detail}")
    return 0


def cmd_halt(config: Config, args: argparse.Namespace) -> int:
    config.halt_file.write_text(f"halted at {utcnow().isoformat()}\n")
    console.print(f"[bold red]halted[/] — {config.halt_file} created. "
                  "Existing positions are still protected; no new entries.")
    return 0


def cmd_resume(config: Config, args: argparse.Namespace) -> int:
    if config.halt_file.exists():
        config.halt_file.unlink()
    Storage(config.db_path).set_kv("halted_day", "")
    console.print("[green]resumed[/]")
    return 0


def cmd_news(config: Config, args: argparse.Namespace) -> int:
    storage = Storage(config.db_path)
    aggregator = build_news_aggregator(config, storage)
    items = aggregator.collect()
    console.print(f"{len(items)} relevant new item(s)\n")
    for i, item in enumerate(items):
        console.print(f"[bold]{i}[/] [dim]({item.source}, {item.age_minutes():.0f}m ago)[/] "
                      f"{item.headline}")
        if item.symbols:
            console.print(f"    [cyan]{', '.join(item.symbols)}[/]")
    return 0


def cmd_dryrun(config: Config, args: argparse.Namespace) -> int:
    """Run news + analysis + sizing, print what would happen, place nothing."""
    from .brain import Brain
    from .broker import build_broker
    from .risk import RiskManager

    config.require_secrets()
    storage = Storage(config.db_path)
    broker = build_broker(config)
    brain = Brain(config)
    risk = RiskManager(config, storage)

    account = broker.get_account()
    positions = broker.get_positions()
    managed = storage.get_positions()
    book = risk.book_equity(account, positions)

    items = build_news_aggregator(config, storage).collect()
    console.print(f"analysing {len(items)} headline(s) against a {book:.2f} book…")
    analysis = brain.analyse(items, account, positions, managed, book)
    console.print(f"\n[italic]{analysis.market_read}[/]\n")

    if not analysis.ideas:
        console.print("[dim]no ideas this cycle[/]")
        return 0

    table = Table(title="what would be traded")
    for col in ("symbol", "action", "conf", "qty", "notional", "stop", "target", "R:R", "verdict"):
        table.add_column(col)
    for idea in analysis.ideas:
        symbol = broker.resolve_symbol(idea.symbol, idea.asset_class)
        if not symbol:
            table.add_row(idea.symbol, idea.action, f"{idea.confidence:.2f}",
                          "-", "-", "-", "-", "-", "[red]unknown symbol[/]")
            continue
        if idea.action == "close":
            table.add_row(symbol, "close", f"{idea.confidence:.2f}",
                          "-", "-", "-", "-", "-", "[yellow]would close[/]")
            continue
        price = broker.get_price(symbol, idea.asset_class) or 0.0
        sizing = risk.evaluate_entry(idea, price, account, positions, managed, symbol)
        if not sizing.ok:
            table.add_row(symbol, idea.action, f"{idea.confidence:.2f}",
                          "-", "-", "-", "-", "-", f"[red]{sizing.reason}[/]")
            continue
        qty = broker.round_qty(symbol, idea.asset_class, sizing.qty)
        table.add_row(
            symbol, idea.action, f"{idea.confidence:.2f}", f"{qty:g}",
            f"{qty * price:.2f}", f"{sizing.stop_loss:.4f}", f"{sizing.take_profit:.4f}",
            f"{sizing.reward_risk:.1f}", "[green]would enter[/]",
        )
    console.print(table)
    for idea in analysis.ideas:
        if idea.thesis:
            console.print(f"  [dim]{idea.symbol}: {idea.thesis}[/]")
    return 0


# ------------------------------------------------------------------ parser


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="boisson", description="Autonomous news-driven trading agent")
    parser.add_argument("-c", "--config", default=None, help="path to config.yaml")
    parser.add_argument("--mode", choices=["sim", "paper", "live"], help="override mode")
    parser.add_argument("--log-level", default=None)
    sub = parser.add_subparsers(dest="command", required=True)

    p = sub.add_parser("run", help="run the agent continuously")
    p.add_argument("--yes", action="store_true", help="skip the live-mode confirmation")
    p.set_defaults(func=cmd_run)

    p = sub.add_parser("once", help="run a single cycle and exit")
    p.add_argument("--yes", action="store_true")
    p.set_defaults(func=cmd_once)

    p = sub.add_parser("status", help="account, book and open positions")
    p.set_defaults(func=cmd_status)

    p = sub.add_parser("history", help="recent trades and decisions")
    p.add_argument("-n", "--limit", type=int, default=20)
    p.set_defaults(func=cmd_history)

    p = sub.add_parser("flat", help="close every open position now")
    p.add_argument("--yes", action="store_true")
    p.set_defaults(func=cmd_flat)

    p = sub.add_parser("halt", help="stop opening new positions")
    p.set_defaults(func=cmd_halt)

    p = sub.add_parser("resume", help="clear the halt")
    p.set_defaults(func=cmd_resume)

    p = sub.add_parser("news", help="show what the news layer collects right now")
    p.set_defaults(func=cmd_news)

    p = sub.add_parser("dryrun", help="analyse and size, but place no orders")
    p.set_defaults(func=cmd_dryrun)

    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    config = load_config(args.config)
    if args.mode:
        config.mode = args.mode
    setup_logging(args.log_level or config.log_level)
    try:
        return args.func(config, args)
    except KeyboardInterrupt:
        console.print("\ninterrupted")
        return 130
    except RuntimeError as exc:
        console.print(f"[bold red]error:[/] {exc}")
        return 1


if __name__ == "__main__":
    sys.exit(main())
