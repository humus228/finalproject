#!/usr/bin/env python3
"""Parse Word_merge doc extract for topics 5.5-5.10."""
import json
import re
import sys
from pathlib import Path

TEXT_PATH = Path(r"C:\Users\Иван\AppData\Local\Temp\word_merge_extract.txt")
OUT_RAW = Path(__file__).resolve().parent.parent / "src/main/resources/seed/tasks_5_5_5_10_raw.json"

TOPIC_START = re.compile(r"(5\.(?:10|5|6|7|8|9))\.\s+([^\n\x07]+?)(?=\n|\x07|$)")
TASK_MARKER = re.compile(r"\x07\s*((?:5\.\d+-\d+|\d+))\s*\x07")
LEVEL = re.compile(r"\[(ЗНАТЬ|УМЕТЬ|ВЛАДЕТЬ)\]")
ANSWER = re.compile(
    r"(?:^|\n)Ответ:\s*(.+?)(?=\n(?:Примечание|Источник|$)|\n\n|\x07|\Z)",
    re.S,
)
NOTE = re.compile(r"\nПримечание:\s*(.+?)(?=\nИсточник|\Z)", re.S)


def split_topics(text: str) -> dict[str, str]:
    matches = list(TOPIC_START.finditer(text))
    sections: dict[str, str] = {}
    for i, m in enumerate(matches):
        num = m.group(1)
        if num not in {"5.5", "5.6", "5.7", "5.8", "5.9", "5.10"}:
            continue
        start = m.start()
        end = matches[i + 1].start() if i + 1 < len(matches) else len(text)
        sections[num] = text[start:end]
    return sections


def parse_tasks(section: str) -> list[dict]:
    markers = list(TASK_MARKER.finditer(section))
    tasks = []
    for i, m in enumerate(markers):
        num = m.group(1)
        start = m.end()
        end = markers[i + 1].start() if i + 1 < len(markers) else len(section)
        body = section[start:end]
        level_m = LEVEL.search(body)
        level = level_m.group(0) if level_m else ""
        answer_m = ANSWER.search(body)
        answer = answer_m.group(1).strip() if answer_m else ""
        note_m = NOTE.search(body)
        note = note_m.group(1).strip() if note_m else ""
        note = re.split(r"\x07+|\f|Задания по темам", note)[0].strip()
        content = body
        if answer_m:
            content = body[: answer_m.start()].strip()
        content = NOTE.sub("", content)
        content = re.sub(r"\nИсточник[^\n]*.*", "", content, flags=re.S).strip()
        tasks.append(
            {
                "num": num,
                "level": level,
                "content": content,
                "answer": answer,
                "note": note,
            }
        )
    return tasks


def main() -> int:
    text = TEXT_PATH.read_text(encoding="utf-8-sig").replace("\r", "\n")
    sections = split_topics(text)
    out = []
    for topic in ["5.5", "5.6", "5.7", "5.8", "5.9", "5.10"]:
        sec = sections.get(topic, "")
        tasks = parse_tasks(sec)
        out.append({"topic": topic, "tasks": tasks})
    OUT_RAW.write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps({item["topic"]: len(item["tasks"]) for item in out}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
