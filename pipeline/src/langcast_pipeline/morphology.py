from __future__ import annotations

import stanza

from .models import Segment, Token

# Stanza uses ISO 639-1 codes; Whisper sometimes reports full English names
# instead, so map those too. Extend as new languages are supported.
_STANZA_LANG_ALIASES = {
    "german": "de", "english": "en", "spanish": "es", "french": "fr",
    "italian": "it", "portuguese": "pt", "russian": "ru", "dutch": "nl",
    "polish": "pl", "japanese": "ja", "chinese": "zh-hans", "turkish": "tr",
}

_pipelines: dict[str, stanza.Pipeline] = {}


def _resolve_lang(lang: str) -> str:
    return _STANZA_LANG_ALIASES.get(lang.lower(), lang.lower())


def get_pipeline(lang: str) -> stanza.Pipeline:
    code = _resolve_lang(lang)
    if code not in _pipelines:
        try:
            _pipelines[code] = stanza.Pipeline(lang=code, processors="tokenize,pos,lemma", verbose=False)
        except Exception:
            stanza.download(code, verbose=False)
            _pipelines[code] = stanza.Pipeline(lang=code, processors="tokenize,pos,lemma", verbose=False)
    return _pipelines[code]


def _parse_feats(feats: str | None) -> dict[str, str]:
    if not feats:
        return {}
    parsed: dict[str, str] = {}
    for pair in feats.split("|"):
        if "=" in pair:
            key, value = pair.split("=", 1)
            parsed[key] = value
    return parsed


def annotate_segments(segments: list[Segment], lang: str) -> None:
    """Attach UD lemma/POS/feature tokens to each segment's source text, in place."""
    nlp = get_pipeline(lang)
    for seg in segments:
        if not seg.source_text:
            continue
        doc = nlp(seg.source_text)
        tokens: list[Token] = []
        for sentence in doc.sentences:
            for word in sentence.words:
                tokens.append(
                    Token(
                        surface=word.text,
                        lemma=word.lemma or word.text,
                        upos=word.upos or "X",
                        feats=_parse_feats(word.feats),
                    )
                )
        seg.tokens = tokens
