from __future__ import annotations

from dataclasses import dataclass, field


@dataclass
class Token:
    """One word with its morphological detail, UD-tagged.

    This mirrors the Token shape described in the project's core conventions
    (surface, lemma, POS, features) closely enough to port later, but keeps
    `feats` as a plain dict here since this is a Python prototype, not the
    eventual TypeScript `core` package.
    """

    surface: str
    lemma: str
    upos: str
    feats: dict[str, str] = field(default_factory=dict)


@dataclass
class Segment:
    start: float
    end: float
    source_text: str
    translated_text: str | None = None
    tokens: list[Token] = field(default_factory=list)


@dataclass
class Episode:
    title: str
    audio_url: str
    published: str | None = None
    guid: str | None = None


@dataclass
class Transcript:
    episode: Episode
    source_lang: str
    target_lang: str
    segments: list[Segment] = field(default_factory=list)
