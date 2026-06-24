#!/usr/bin/env python3
"""Convert raw parsed tasks 5.11-5.20 into obshchestvoznanie-pravo.json task objects."""
import importlib.util
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RAW_PATH = ROOT / "src/main/resources/seed/tasks_5_11_5_20_raw.json"
SEED_PATH = ROOT / "src/main/resources/seed/obshchestvoznanie-pravo.json"

spec = importlib.util.spec_from_file_location(
    "task_answer_utils",
    Path(__file__).resolve().parent / "task_answer_utils.py",
)
utils = importlib.util.module_from_spec(spec)
spec.loader.exec_module(utils)

OPTION_RE = re.compile(r"(?<!\d)(\d+)\)\s*")


def parse_mc_options(question: str) -> tuple[str, list[str], int] | None:
    if "единственно верное" not in question.lower():
        return None
    matches = list(OPTION_RE.finditer(question))
    if len(matches) < 2:
        return None
    options = []
    for idx, match in enumerate(matches):
        start = match.end()
        end = matches[idx + 1].start() if idx + 1 < len(matches) else len(question)
        options.append(question[start:end].strip())
    stem = question[: matches[0].start()].strip()
    return stem, options, len(options)


def convert_task(raw: dict) -> dict:
    question, answer = utils.extract_answer_and_question(
        raw["content"], raw.get("answer") or ""
    )
    explanation = (raw.get("note") or "").strip()

    mc = parse_mc_options(question)
    if mc:
        stem, options, n = mc
        correct_idx = 0
        if answer.isdigit():
            correct_idx = max(0, min(n - 1, int(answer) - 1))
        task = {
            "type": "MULTIPLE_CHOICE",
            "questionText": stem,
            "options": options,
            "correctOptionIndex": correct_idx,
        }
    else:
        task = {
            "type": "TEXT",
            "questionText": question,
            "correctAnswers": utils.build_correct_answers(answer, question),
        }
    if explanation:
        task["explanation"] = explanation
    return task


def main() -> int:
    raw_topics = json.loads(RAW_PATH.read_text(encoding="utf-8"))
    seed = json.loads(SEED_PATH.read_text(encoding="utf-8"))
    raw_by_topic = {item["topic"]: item["tasks"] for item in raw_topics}

    for topic_node in seed["topics"]:
        match = re.match(r"^(5\.\d+)\.", topic_node["name"])
        if not match:
            continue
        topic_num = match.group(1)
        if topic_num not in raw_by_topic:
            continue
        raw_tasks = raw_by_topic[topic_num]
        subtopics = topic_node["subtopics"]
        if len(raw_tasks) != len(subtopics):
            raise SystemExit(
                f"Topic {topic_num}: {len(raw_tasks)} tasks vs {len(subtopics)} subtopics"
            )
        topic_node["subtopics"] = [
            {
                "name": sub["name"] if isinstance(sub, dict) else sub,
                "task": convert_task(raw),
            }
            for sub, raw in zip(subtopics, raw_tasks)
        ]

    SEED_PATH.write_text(
        json.dumps(seed, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print("Updated", SEED_PATH)
    return 0


if __name__ == "__main__":
    sys.exit(main())
