#!/usr/bin/env python3
"""Parse tasks_5_11_5_20.docx extract for topics 5.11-5.20."""
import json
import re
import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
DOCX_PATH = Path(r"C:\Users\Иван\Downloads\tasks_5_11_5_20.docx")
TEXT_PATH = Path(r"C:\Users\Иван\AppData\Local\Temp\tasks_5_11_5_20_extract.txt")
OUT_RAW = ROOT / "src/main/resources/seed/tasks_5_11_5_20_raw.json"

TOPICS = [f"5.{i}" for i in range(11, 21)]
TOPIC_HEADER = re.compile(r"^5\.(?:1[1-9]|20)\.\s")
TASK_RE = re.compile(
    r"(?m)^(\d+)\n\[(ЗНАТЬ|УМЕТЬ|ВЛАДЕТЬ)\]\s*(.*?)(?=^\d+\n\[(?:ЗНАТЬ|УМЕТЬ|ВЛАДЕТЬ)\]|\Z)",
    re.S,
)
ANSWER_INLINE = re.compile(
    r"(?m)^(?:Примерный )?Ответ(?:[^\n]*?)[:.]?\s*(.+)$",
    re.S,
)


def extract_docx(docx_path: Path, out_path: Path) -> str:
    with zipfile.ZipFile(docx_path) as zf:
        xml = zf.read("word/document.xml")
    root = ET.fromstring(xml)
    tag = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}t"
    lines = []
    for paragraph in root.iter(
        "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}p"
    ):
        parts = [node.text or "" for node in paragraph.iter(tag)]
        lines.append("".join(parts))
    text = "\n".join(lines)
    out_path.write_text(text, encoding="utf-8")
    return text


def get_topic_section(text: str, topic: str) -> str:
    match = re.search(rf"(?m)^{re.escape(topic)}\.\s", text)
    if not match:
        return ""
    tail = text[match.end() :]
    next_topic = re.search(r"(?m)^5\.\d+\.\s", tail)
    end = match.end() + next_topic.start() if next_topic else len(text)
    return text[match.start() : end]


def letter_markers(question: str) -> list[str]:
    markers = re.findall(r"(?m)^([А-ЯЁ])\)", question)
    if markers:
        return markers
    return re.findall(r"(?:^|\n)([А-ЯЁ])\)", question)


def decode_digit_answer(digits: str, question: str) -> str:
    letters = letter_markers(question)
    if letters and len(digits) == len(letters):
        return ", ".join(f"{letters[i]}–{digits[i]}" for i in range(len(digits)))
    if re.search(r"\d+\)", question) and digits.isdigit() and len(digits) <= 10:
        return ", ".join(list(digits))
    return digits


ANSWER_LINE = re.compile(r"(?m)^([А-ЯЁ][^\n]*[—–-][^\n]+)$")


def extract_text_answer(question_block: str, level: str) -> tuple[str, str]:
    inline = ANSWER_INLINE.search(question_block)
    if inline:
        return question_block[: inline.start()].strip(), inline.group(1).strip()

    lines = [line for line in question_block.split("\n") if line.strip()]
    if not lines:
        return "", ""

    if re.fullmatch(r"\d+", lines[-1].strip()):
        return "\n".join(lines[:-1]).strip(), decode_digit_answer(
            lines[-1].strip(), question_block
        )

    answer_line = ANSWER_LINE.search(question_block)
    if answer_line and answer_line.start() > len(question_block) // 3:
        return (
            question_block[: answer_line.start()].strip(),
            answer_line.group(1).strip(),
        )

    if level == "ВЛАДЕТЬ" and len(lines) >= 2:
        last = lines[-1].strip()
        if not re.match(r"^\d+\)", last):
            return "\n".join(lines[:-1]).strip(), last

    return question_block.strip(), ""


def split_skill_and_question(
    raw_body: str, level: str
) -> tuple[str, str, str]:
    body = raw_body.strip()
    if not body:
        return "", "", ""

    first_line, _, rest = body.partition("\n")
    skill = first_line.strip()
    question, answer = extract_text_answer(rest, level)
    return skill, question, answer


def parse_tasks(section: str) -> list[dict]:
    tasks = []
    for match in TASK_RE.finditer(section):
        raw_body = match.group(3)
        level = match.group(2)
        skill, question, answer = split_skill_and_question(raw_body, level)
        content_parts = [f"[{level}] {skill}"]
        if question:
            content_parts.append(question)
        tasks.append(
            {
                "num": match.group(1),
                "level": f"[{level}]",
                "content": "\n".join(content_parts),
                "answer": answer,
                "note": "",
            }
        )
    return tasks


def main() -> int:
    if DOCX_PATH.exists():
        text = extract_docx(DOCX_PATH, TEXT_PATH)
    else:
        text = TEXT_PATH.read_text(encoding="utf-8")

    out = []
    counts = {}
    for topic in TOPICS:
        section = get_topic_section(text, topic)
        tasks = parse_tasks(section)
        counts[topic] = len(tasks)
        out.append({"topic": topic, "tasks": tasks})

    OUT_RAW.write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(counts, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
