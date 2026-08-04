from __future__ import annotations

import os
from dataclasses import dataclass

from dotenv import load_dotenv

load_dotenv()


@dataclass
class Config:
    openai_api_key: str
    deepl_api_key: str

    @classmethod
    def from_env(cls) -> "Config":
        openai_key = os.environ.get("OPENAI_API_KEY")
        deepl_key = os.environ.get("DEEPL_API_KEY")
        missing = [name for name, value in [
            ("OPENAI_API_KEY", openai_key),
            ("DEEPL_API_KEY", deepl_key),
        ] if not value]
        if missing:
            raise RuntimeError(
                f"Missing required environment variables: {', '.join(missing)}. "
                "Copy .env.example to .env and fill them in."
            )
        return cls(openai_api_key=openai_key, deepl_api_key=deepl_key)
