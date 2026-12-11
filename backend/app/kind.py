"""Keep it kind: a short check for the worst words in comments and usernames.

The game is for kids, and comments and usernames are public. This is a small,
deliberately narrow list of strong swear words and slurs. Animal words that a
longer filter would catch (tit, booby, shag, cock, dick in "dickcissel", bastard
in "bastard wing", pussy willow) are left alone on purpose. Reports
(app/safety.py) handle the rest.
"""

from __future__ import annotations

import re

# Look-alike digits and symbols ("sh1t", "@ss") read as letters.
_LEET = str.maketrans({"0": "o", "1": "i", "!": "i", "3": "e", "4": "a", "@": "a", "5": "s", "$": "s", "7": "t"})

# Letters may repeat ("fuuuck"); matched anywhere inside a word ("fuckface").
_ROOTS = re.compile("|".join([
    r"f+u+c+k", r"c+u+n+t", r"s+h+i+t(?!a)", r"b+i+t+c+h", r"w+h+o+r+e", r"s+l+u+t",
    r"n+i+g+g+(?:e+r|a)", r"f+a+g+g+o+t", r"a+s+s+h+o+l+e", r"r+e+t+a+r+d(?!a)", r"m+o+t+h+e+r+f",
]))


def _words(text: str) -> list[str]:
    """Each word, lower case, with look-alikes swapped and dots/dashes inside it dropped ("f.u.c.k")."""
    return [re.sub(r"[^a-z]", "", w) for w in text.lower().translate(_LEET).split()]


def rude(text: str) -> bool:
    """True when the text has one of the listed words in it."""
    return any(_ROOTS.search(w) for w in _words(text))


KIND_MESSAGE = "Please keep it kind: that word isn't allowed here."
