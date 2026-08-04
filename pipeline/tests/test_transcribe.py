from langcast_pipeline.models import Segment
from langcast_pipeline.transcribe import merge_into_sentences


def test_merges_segments_until_sentence_ending_punctuation():
    segments = [
        Segment(start=0.0, end=1.5, source_text="Bu uçağın içinde ki sarıklı"),
        Segment(start=1.5, end=3.0, source_text="cübbeli bir adam Orta Doğu'nun"),
        Segment(start=3.0, end=4.5, source_text="ve İran'ın kaderini değiştirecekti."),
        Segment(start=4.5, end=6.0, source_text="Bugün bu videoda konuşacağız."),
    ]

    merged = merge_into_sentences(segments)

    assert len(merged) == 2
    assert merged[0].start == 0.0
    assert merged[0].end == 4.5
    assert merged[0].source_text == (
        "Bu uçağın içinde ki sarıklı cübbeli bir adam Orta Doğu'nun ve İran'ın kaderini değiştirecekti."
    )
    assert merged[1].start == 4.5
    assert merged[1].end == 6.0


def test_segment_ending_in_sentence_punctuation_is_not_merged_with_next():
    segments = [
        Segment(start=0.0, end=1.0, source_text="Hazırsan başlayalım."),
        Segment(start=1.0, end=2.0, source_text="Hümeyni nasıl iktidara geldi?"),
    ]

    merged = merge_into_sentences(segments)

    assert [s.source_text for s in merged] == ["Hazırsan başlayalım.", "Hümeyni nasıl iktidara geldi?"]


def test_skips_empty_segments():
    segments = [
        Segment(start=0.0, end=1.0, source_text=""),
        Segment(start=1.0, end=2.0, source_text="Merhaba."),
    ]

    merged = merge_into_sentences(segments)

    assert len(merged) == 1
    assert merged[0].source_text == "Merhaba."


def test_forces_a_cut_after_max_duration_even_without_punctuation():
    # Simulates a long run-on stretch where Whisper never emits terminal
    # punctuation — should still get cut rather than merging unboundedly.
    segments = [Segment(start=i * 5.0, end=(i + 1) * 5.0, source_text=f"word{i}") for i in range(6)]

    merged = merge_into_sentences(segments)

    assert len(merged) >= 2
    assert all((seg.end - seg.start) <= 25.0 for seg in merged)


def test_unterminated_trailing_buffer_is_still_flushed():
    segments = [Segment(start=0.0, end=1.0, source_text="no punctuation here")]

    merged = merge_into_sentences(segments)

    assert len(merged) == 1
    assert merged[0].source_text == "no punctuation here"
