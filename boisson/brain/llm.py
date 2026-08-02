"""The analysis call: news + portfolio in, structured decisions out."""

from __future__ import annotations

import logging
from typing import Any

from tenacity import (
    retry,
    retry_if_exception_type,
    stop_after_attempt,
    wait_exponential,
)

from ..config import Config
from ..models import Account, Analysis, BrokerPosition, ManagedPosition, NewsItem, TradeIdea
from .prompts import ANALYSIS_TOOL, SYSTEM_PROMPT, build_user_message

log = logging.getLogger(__name__)


class TransientLLMError(RuntimeError):
    pass


class Brain:
    def __init__(self, config: Config) -> None:
        from anthropic import Anthropic

        self.config = config
        self.client = Anthropic(
            api_key=config.anthropic_api_key,
            timeout=config.llm.timeout_seconds,
        )
        self.last_usage: dict[str, int] = {}

    @retry(
        retry=retry_if_exception_type(TransientLLMError),
        stop=stop_after_attempt(3),
        wait=wait_exponential(multiplier=2, min=2, max=20),
        reraise=True,
    )
    def _call(self, system: str, user: str) -> Any:
        import anthropic

        try:
            return self.client.messages.create(
                model=self.config.llm.model,
                max_tokens=self.config.llm.max_tokens,
                # Sampling parameters (temperature/top_p/top_k) are rejected with a
                # 400 on current models; steering happens in the prompt instead.
                output_config={"effort": self.config.llm.effort},
                # The system prompt and tool schema are byte-identical on every
                # cycle, so cache them: at ~288 calls/day that is most of the
                # input bill served at cache-read rates.
                system=[
                    {
                        "type": "text",
                        "text": system,
                        "cache_control": {"type": "ephemeral"},
                    }
                ],
                tools=[ANALYSIS_TOOL],
                tool_choice={"type": "tool", "name": ANALYSIS_TOOL["name"]},
                messages=[{"role": "user", "content": user}],
            )
        except (
            anthropic.RateLimitError,
            anthropic.APITimeoutError,
            anthropic.APIConnectionError,
            anthropic.InternalServerError,
        ) as exc:
            raise TransientLLMError(str(exc)) from exc

    def analyse(
        self,
        items: list[NewsItem],
        account: Account,
        positions: list[BrokerPosition],
        managed: dict[str, ManagedPosition],
        book_equity: float,
    ) -> Analysis:
        user = build_user_message(
            items, account, positions, managed, self.config, book_equity
        )
        log.debug("prompt:\n%s", user)

        try:
            response = self._call(SYSTEM_PROMPT, user)
        except Exception as exc:
            log.error("analysis call failed: %s", exc)
            return Analysis(market_read=f"llm error: {exc}", ideas=[])

        usage = getattr(response, "usage", None)
        if usage:
            self.last_usage = {
                "input_tokens": getattr(usage, "input_tokens", 0),
                "output_tokens": getattr(usage, "output_tokens", 0),
                "cache_read_input_tokens": getattr(usage, "cache_read_input_tokens", 0),
                "cache_creation_input_tokens": getattr(usage, "cache_creation_input_tokens", 0),
            }
            log.debug("token usage: %s", self.last_usage)

        stop_reason = getattr(response, "stop_reason", None)
        if stop_reason == "refusal":
            log.warning("model declined this batch of headlines")
            return Analysis(market_read="model declined to analyse this batch", ideas=[])
        if stop_reason == "max_tokens":
            log.warning("response hit max_tokens — raise llm.max_tokens or lower llm.effort")

        payload = _extract_tool_input(response)
        if payload is None:
            log.warning("model returned no tool call (stop_reason=%s)", stop_reason)
            return Analysis(market_read="no structured output", ideas=[])

        return _parse_analysis(payload)


def _extract_tool_input(response: Any) -> dict[str, Any] | None:
    for block in getattr(response, "content", []) or []:
        if getattr(block, "type", None) == "tool_use" and block.name == ANALYSIS_TOOL["name"]:
            return dict(block.input)
    return None


def _parse_analysis(payload: dict[str, Any]) -> Analysis:
    """Validate item by item so one malformed idea cannot void the whole cycle."""
    ideas: list[TradeIdea] = []
    for raw in payload.get("ideas", []) or []:
        try:
            idea = TradeIdea.model_validate(raw)
        except Exception as exc:
            log.warning("dropping malformed idea %s: %s", raw, exc)
            continue
        if idea.action == "skip":
            continue
        ideas.append(idea)
    return Analysis(market_read=str(payload.get("market_read", ""))[:1000], ideas=ideas)
