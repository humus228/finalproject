#!/usr/bin/env python3
"""Helpers to extract EGE-style answers and build acceptable answer variants."""
import re

INLINE_ANSWER = re.compile(
    r"(?:^|\n|\s)(?:Примерный )?[Оо]твет(?:[^\n]*?)[:.]?\s*(.+?)(?:\x07|\Z)",
    re.S | re.IGNORECASE,
)
LETTER_PAIR = re.compile(r"([А-ЯЁ])\s*[—–\-]\s*(\d+)", re.I)


def strip_skill_prefix(content: str) -> str:
    text = content.replace("\x07", "\n")
    text = re.sub(r"^\[(ЗНАТЬ|УМЕТЬ|ВЛАДЕТЬ)\][^\n]*\n?", "", text, count=1).strip()
    return re.sub(r"\n{3,}", "\n\n", text)


def extract_answer_and_question(content: str, answer: str = "") -> tuple[str, str]:
    text = strip_skill_prefix(content)
    answer = (answer or "").strip()

    if not answer:
        match = INLINE_ANSWER.search(text)
        if match:
            answer = match.group(1).strip()
            text = text[: match.start()].strip()

    text = re.sub(r"\nИсточник[^\n]*.*", "", text, flags=re.S).strip()
    return text, answer


def digit_variants(value: str) -> list[str]:
    digits = re.sub(r"\D", "", value)
    if not digits:
        return []
    variants = [digits, ", ".join(list(digits))]
    if len(digits) > 1:
        variants.append(", ".join(digits.split()))
    return variants


def correspondence_variants(value: str) -> list[str]:
    pairs = LETTER_PAIR.findall(value)
    if not pairs:
        return []
    variants = [
        value,
        value.replace("–", "-").replace("—", "-"),
    ]
    formatted = ", ".join(f"{letter.upper()}–{digit}" for letter, digit in pairs)
    hyphen = ", ".join(f"{letter.upper()}-{digit}" for letter, digit in pairs)
    digits = "".join(digit for _, digit in pairs)
    variants.extend([formatted, hyphen, digits])
    return variants


def build_correct_answers(answer: str, question: str = "") -> list[str]:
    answer = (answer or "").strip()
    if not answer and question:
        match = INLINE_ANSWER.search(question)
        if match:
            answer = match.group(1).strip()

    if not answer:
        return []

    variants = [answer]
    if re.fullmatch(r"\d+", answer):
        variants.extend(digit_variants(answer))
    elif re.search(r"[А-ЯЁ]\s*[—–\-]\s*\d", answer, re.I):
        variants.extend(correspondence_variants(answer))
    elif re.match(r"^[\d,\s]+$", answer):
        variants.extend(digit_variants(answer))
    else:
        normalized = re.sub(r"\s+", " ", answer)
        if normalized not in variants:
            variants.append(normalized)

    seen: set[str] = set()
    result: list[str] = []
    for item in variants:
        cleaned = item.strip()
        if cleaned and cleaned not in seen:
            seen.add(cleaned)
            result.append(cleaned)
    return result
