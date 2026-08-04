from langcast_pipeline.morphology import _parse_feats, _resolve_lang


def test_parse_feats_splits_ud_format_string():
    assert _parse_feats("Case=Nom|Gender=Fem|Number=Sing") == {
        "Case": "Nom",
        "Gender": "Fem",
        "Number": "Sing",
    }


def test_parse_feats_handles_none_and_empty():
    assert _parse_feats(None) == {}
    assert _parse_feats("") == {}


def test_resolve_lang_maps_whisper_language_names_to_iso_codes():
    assert _resolve_lang("German") == "de"
    assert _resolve_lang("de") == "de"
