import dataclasses

from langcast_pipeline.models import Episode, Segment, Token, Transcript


def test_transcript_serializes_to_plain_dict():
    transcript = Transcript(
        episode=Episode(title="Ep 1", audio_url="https://example.com/ep1.mp3"),
        source_lang="de",
        target_lang="en",
        segments=[
            Segment(
                start=0.0,
                end=1.5,
                source_text="Hallo Welt",
                translated_text="Hello world",
                tokens=[
                    Token(surface="Hallo", lemma="hallo", upos="INTJ"),
                    Token(surface="Welt", lemma="Welt", upos="NOUN", feats={"Case": "Nom", "Gender": "Fem"}),
                ],
            )
        ],
    )

    as_dict = dataclasses.asdict(transcript)

    assert as_dict["source_lang"] == "de"
    assert as_dict["segments"][0]["tokens"][1]["feats"] == {"Case": "Nom", "Gender": "Fem"}


def test_token_feats_default_to_empty_dict():
    token = Token(surface="Welt", lemma="Welt", upos="NOUN")
    assert token.feats == {}
