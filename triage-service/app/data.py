"""Synthetic support-ticket generator.

WHY SYNTHETIC: there is no real labelled support data in this repo. The generator builds
tickets from phrase pools and then deliberately makes them messy so the classifier has
to do real work:

  * every category shares generic filler phrases,
  * ~20% of tickets mention a "confusing" phrase from another category,
  * priority cues are only present in ~75% of tickets (the rest are genuinely ambiguous),
  * words are randomly dropped and letters swapped to imitate typos,
  * ~4% of category labels and ~8% of priority labels are flipped (label noise).

The numbers it produces are therefore NOT a claim about performance on real customer data.
Swap `generate_dataset` for a real CSV loader to get meaningful metrics.
"""
from __future__ import annotations

import random

CATEGORIES = ["BILLING", "TECHNICAL", "ACCOUNT", "GENERAL"]
PRIORITIES = ["LOW", "MEDIUM", "HIGH", "URGENT"]

CATEGORY_PHRASES = {
    "BILLING": [
        "I was charged twice on my invoice",
        "my payment did not go through",
        "I need a refund for last month",
        "the subscription price changed without notice",
        "I never received a receipt for my purchase",
        "there is a wrong amount on my billing statement",
        "please cancel my subscription and stop charging my card",
        "my credit card was declined at checkout",
    ],
    "TECHNICAL": [
        "the app crashes when I open the dashboard",
        "I get an error message when uploading a file",
        "the page is very slow and sometimes times out",
        "the export feature is not working",
        "there is a bug in the search results",
        "the API returns a 500 error",
        "the mobile app freezes on startup",
        "notifications are broken and never arrive",
    ],
    "ACCOUNT": [
        "I forgot my password and cannot reset it",
        "my account is locked after too many login attempts",
        "I want to change the email address on my account",
        "two factor authentication codes are not arriving",
        "I need to update my username",
        "please delete my account and personal data",
        "I cannot log in with my new password",
        "how do I add another user to my account",
    ],
    "GENERAL": [
        "what are your opening hours",
        "do you offer a student discount",
        "I would like to suggest a new feature",
        "where can I find the documentation",
        "can I get a demo of the product",
        "I have some general feedback about the website",
        "who should I contact about a partnership",
        "is there a user community or forum",
    ],
}

PRIORITY_CUES = {
    "URGENT": [
        "our production system is down",
        "all users are affected right now",
        "this is a security breach",
        "we are losing data",
        "total outage since this morning",
    ],
    "HIGH": [
        "I am blocked and cannot continue",
        "we have a deadline tomorrow",
        "please help as soon as possible",
        "this is stopping my work",
        "I am unable to proceed",
    ],
    "MEDIUM": [
        "it is not working as expected",
        "this has been happening for a few days",
        "it is an inconvenience but I can work around it",
        "could someone take a look",
    ],
    "LOW": [
        "just a quick question",
        "no rush at all",
        "this is only a suggestion",
        "whenever you have time",
        "not urgent",
    ],
}

OPENERS = ["Hi team,", "Hello,", "Good morning,", "Hey,", "To whom it may concern,", ""]
CLOSERS = ["Thanks in advance.", "Thank you.", "Regards.", "Please advise.", "Best wishes.", ""]
FILLER = ["I have been a customer for a year.", "I tried again this morning.", "See the details below.",
          "I already checked the help page.", "My colleague has the same problem."]

PRIORITY_WEIGHTS = [0.25, 0.40, 0.25, 0.10]  # LOW, MEDIUM, HIGH, URGENT


def _typo(word: str, rng: random.Random) -> str:
    if len(word) > 4 and rng.random() < 0.5:
        i = rng.randrange(1, len(word) - 2)
        return word[:i] + word[i + 1] + word[i] + word[i + 2:]
    return word


def _noisy(text: str, rng: random.Random) -> str:
    words = []
    for word in text.split():
        if rng.random() < 0.06:
            continue  # dropped word
        words.append(_typo(word, rng) if rng.random() < 0.05 else word)
    return " ".join(words)


def generate_dataset(n_samples: int = 6000, seed: int = 42):
    """Return a list of dicts: {text, category, priority}."""
    rng = random.Random(seed)
    rows = []
    for _ in range(n_samples):
        category = rng.choice(CATEGORIES)
        priority = rng.choices(PRIORITIES, weights=PRIORITY_WEIGHTS)[0]

        parts = [rng.choice(OPENERS), rng.choice(CATEGORY_PHRASES[category]) + "."]
        if rng.random() < 0.20:  # confusing phrase from another category
            other = rng.choice([c for c in CATEGORIES if c != category])
            parts.append("Also, " + rng.choice(CATEGORY_PHRASES[other]) + ".")
        if rng.random() < 0.75:
            parts.append(rng.choice(PRIORITY_CUES[priority]).capitalize() + ".")
        if rng.random() < 0.5:
            parts.append(rng.choice(FILLER))
        parts.append(rng.choice(CLOSERS))
        text = _noisy(" ".join(p for p in parts if p), rng)

        label_category, label_priority = category, priority
        if rng.random() < 0.04:
            label_category = rng.choice([c for c in CATEGORIES if c != category])
        if rng.random() < 0.08:
            label_priority = rng.choice([p for p in PRIORITIES if p != priority])

        rows.append({"text": text, "category": label_category, "priority": label_priority})
    return rows
