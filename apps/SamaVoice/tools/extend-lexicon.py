#!/usr/bin/env python3
"""Fills the gaps in Kokoro's English word list for SAM Voice (D64).

sherpa-onnx reads Kokoro's pronunciations from a word list (lexicon-us-en.txt) and silently skips
any word that isn't in it. That list misses many everyday forms ("supported", "noticed") and
rarer words ("savasana"). This script writes an extra word list for every word in a large
English dictionary that the original lacks:

  1. misaki's own lexicon (Kokoro's pronunciation tool, Apache-2.0), which knows how to add
     -s, -ed and -ing to the words it has;
  2. otherwise espeak-ng's rules, mapped to Kokoro's phonemes by misaki's espeak fallback.

Words whose phonemes Kokoro can't say (a symbol missing from tokens.txt) are left out.

Usage: extend-lexicon.py <lexicon-us-en.txt> <tokens.txt> <out.txt> <word list>...
Run with python -I in the build container (build/voice/Containerfile).
"""
import re
import sys
import time

from misaki import en
from misaki.espeak import EspeakFallback


def main():
    lexicon_path, tokens_path, out_path, *word_lists = sys.argv[1:]
    known = set()
    with open(lexicon_path, encoding="utf-8") as f:
        for line in f:
            known.add(line.split(" ", 1)[0])
    tokens = set()
    with open(tokens_path, encoding="utf-8") as f:
        for line in f:
            token = line.rstrip("\n").rsplit(" ", 1)[0]
            if token:
                tokens.add(token)

    words = set()
    for path in word_lists:
        with open(path, encoding="utf-8", errors="ignore") as f:
            for line in f:
                word = line.strip().lower()
                # Plain words, with an apostrophe or hyphen inside at most (don't, it's).
                if re.fullmatch(r"[a-z]+(?:['-][a-z]+)*", word) and word not in known:
                    words.add(word)

    lexicon = en.Lexicon(british=False)
    ctx = en.TokenContext()
    counts = {"misaki": 0, "espeak": 0, "unsayable": 0, "none": 0}
    start = time.time()
    found = {}
    need_espeak = []
    for word in sorted(words):
        for tag in ("NN", "VBD", "VBZ", "VBG", "JJ", "RB"):
            try:
                phonemes, _ = lexicon(en.MToken(text=word, tag=tag, whitespace=""), ctx)
            except Exception:  # noqa: BLE001 - one odd word mustn't stop the build
                phonemes = None
            if phonemes:
                found[word] = (phonemes, "misaki")
                break
        else:
            need_espeak.append(word)

    # espeak-ng for the rest, in batches (one call per word is slow). misaki's EspeakFallback
    # does the mapping to Kokoro's phonemes; it's handed the batch's results one at a time.
    fallback = EspeakFallback(british=False)
    real_backend = fallback.backend

    class Batch:
        def __init__(self, results):
            self.results = results

        def phonemize(self, texts):
            return [self.results[texts[0]]]

    for i in range(0, len(need_espeak), 2000):
        chunk = need_espeak[i:i + 2000]
        fallback.backend = Batch(dict(zip(chunk, real_backend.phonemize(chunk))))
        for word in chunk:
            try:
                phonemes, _ = fallback(en.MToken(text=word, tag="NN", whitespace=""))
            except Exception:  # noqa: BLE001
                phonemes = None
            if phonemes:
                found[word] = (phonemes, "espeak")
            else:
                counts["none"] += 1

    with open(out_path, "w", encoding="utf-8") as out:
        for word in sorted(found):
            phonemes, source = found[word]
            phonemes = phonemes.replace(" ", "")
            if any(p not in tokens for p in phonemes):
                counts["unsayable"] += 1
                continue
            out.write(word + " " + " ".join(phonemes) + "\n")
            counts[source] += 1
    print(f"{len(known)} words already known; {len(words)} missing; added "
          f"{counts['misaki']} from misaki and {counts['espeak']} from espeak-ng; "
          f"skipped {counts['unsayable']} unsayable and {counts['none']} unknown "
          f"({time.time() - start:.0f}s)", flush=True)


if __name__ == "__main__":
    main()
