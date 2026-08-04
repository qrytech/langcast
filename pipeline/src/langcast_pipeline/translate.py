from __future__ import annotations

import time

import deepl

from .models import Segment

# DeepL accepts multiple texts per request (up to 50), which is both far
# faster than one call per segment and avoids tripping its rate limits.
_BATCH_SIZE = 50
_MAX_RETRIES = 5

# DeepL's language codes, keyed by both ISO 639-1 codes and the English names
# Whisper returns in its `language` field. Extend this as new languages are
# supported — see https://developers.deepl.com/docs/api-reference/glossaries
# for the full list.
_LANG_TO_DEEPL = {
    "de": "DE", "german": "DE",
    "en": "EN-US", "english": "EN-US",
    "es": "ES", "spanish": "ES",
    "fr": "FR", "french": "FR",
    "it": "IT", "italian": "IT",
    "pt": "PT-PT", "portuguese": "PT-PT",
    "ru": "RU", "russian": "RU",
    "nl": "NL", "dutch": "NL",
    "pl": "PL", "polish": "PL",
    "ja": "JA", "japanese": "JA",
    "zh": "ZH", "chinese": "ZH",
    "tr": "TR", "turkish": "TR",
}


def to_deepl_code(lang: str) -> str:
    code = _LANG_TO_DEEPL.get(lang.lower())
    if code is None:
        raise ValueError(f"No DeepL mapping for language '{lang}'. Add one in translate.py.")
    return code


def _translate_batch_with_retry(
    translator: deepl.Translator, texts: list[str], source_code: str, target_code: str
) -> list[deepl.TextResult]:
    for attempt in range(_MAX_RETRIES):
        try:
            return translator.translate_text(
                texts, source_lang=source_code, target_lang=target_code
            )
        except (deepl.exceptions.TooManyRequestsException, deepl.exceptions.ConnectionException):
            if attempt == _MAX_RETRIES - 1:
                raise
            time.sleep(2**attempt)
    raise AssertionError("unreachable")


def translate_segments(
    segments: list[Segment],
    source_lang: str,
    target_lang: str,
    auth_key: str,
) -> None:
    """Translate each segment's source text in place.

    Segments are batched into a handful of API calls (each text is still
    translated independently — DeepL gives no cross-segment context either
    way), which is both much faster and avoids per-call rate limits.
    """
    translator = deepl.Translator(auth_key)
    # DeepL only accepts base language codes (no regional variant) as a source.
    source_code = to_deepl_code(source_lang).split("-")[0]
    target_code = to_deepl_code(target_lang)

    translatable = [seg for seg in segments if seg.source_text]
    for i in range(0, len(translatable), _BATCH_SIZE):
        batch = translatable[i : i + _BATCH_SIZE]
        results = _translate_batch_with_retry(
            translator, [seg.source_text for seg in batch], source_code, target_code
        )
        for seg, result in zip(batch, results):
            seg.translated_text = result.text
