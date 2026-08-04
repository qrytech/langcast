import pytest

from langcast_pipeline.translate import to_deepl_code


def test_to_deepl_code_accepts_iso_code_and_english_name():
    assert to_deepl_code("de") == "DE"
    assert to_deepl_code("German") == "DE"


def test_to_deepl_code_raises_for_unknown_language():
    with pytest.raises(ValueError):
        to_deepl_code("klingon")
