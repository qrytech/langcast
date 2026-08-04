"""Ad-hoc helper: render a pipeline JSON transcript as a readable side-by-side
text file for manual review. Not part of the package — a throwaway script.
"""
import json
import sys
from pathlib import Path


def format_ts(seconds: float) -> str:
    m, s = divmod(int(seconds), 60)
    return f"{m:02d}:{s:02d}"


def main() -> None:
    in_path = Path(sys.argv[1])
    out_path = Path(sys.argv[2])
    data = json.loads(in_path.read_text(encoding="utf-8"))

    lines = [
        f"# {data['episode']['title']}",
        f"source: {data['source_lang']} -> target: {data['target_lang']}",
        f"segments: {len(data['segments'])}",
        "",
    ]
    for seg in data["segments"]:
        lines.append(f"[{format_ts(seg['start'])}-{format_ts(seg['end'])}]")
        lines.append(f"  TR: {seg['source_text']}")
        lines.append(f"  EN: {seg['translated_text']}")
        tokens = ", ".join(f"{t['surface']}({t['upos']})" for t in seg["tokens"])
        lines.append(f"  tokens: {tokens}")
        lines.append("")

    out_path.write_text("\n".join(lines), encoding="utf-8")
    print(f"wrote {out_path} ({len(data['segments'])} segments)")


if __name__ == "__main__":
    main()
