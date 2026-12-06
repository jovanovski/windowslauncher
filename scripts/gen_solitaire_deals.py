#!/usr/bin/env python3
"""
Generate Klondike deals that are proven winnable, for the Solitaire app.

Rules match SolitareGame.kt: draw 3, unlimited passes through the stock,
only the top waste card is playable, foundation cards may move back down.

Each output line is one 52-card deck in deal order, one char per card
(see ALPHABET). Card index = suit * 13 + (rank - 1), suits ordered
CLUB, DIAMOND, HEART, SPADE like the Suit enum. The game deals deck[0..27]
to the tableaus column by column (column i gets i + 1 cards, last face up)
and deck[28..51] to the stock, where the last card is drawn first.

A deal is only written out when the solver finds a full win for it, so
every line is guaranteed winnable. Deals the solver gives up on are dropped
(some of those are winnable too; that only costs variety, not correctness).

Usage: python3 scripts/gen_solitaire_deals.py COUNT OUT_FILE [NODE_LIMIT]
"""
import multiprocessing as mp
import random
import sys

ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
NODE_LIMIT = 300_000


def suit(c):
    return c // 13


def rank(c):
    return c % 13 + 1


def red(c):
    return suit(c) in (1, 2)


def fits_on(c, target):
    return red(c) != red(target) and rank(c) == rank(target) - 1


# State: (tab, found, stock, waste)
#   tab   - tuple of 7 (hidden_tuple, faceup_tuple)
#   found - tuple of 4 ints, highest rank on each suit's foundation (0 = empty)
#   stock - tuple, top card last
#   waste - tuple, top card last


def talon_positions(stock, waste):
    """Every (stock, waste) reachable by drawing/recycling alone, with a
    non-empty waste. Returns list of (stock, waste) whose top waste card can
    be played."""
    seen = set()
    out = []
    s, w = stock, waste
    recycled = False
    while True:
        key = (len(s), len(w))
        if key in seen:
            break
        seen.add(key)
        if w:
            out.append((s, w))
        if s:
            n = min(3, len(s))
            drawn = s[-n:][::-1]
            s, w = s[:-n], w + drawn
        else:
            if recycled or not w:
                break
            recycled = True
            s, w = w[::-1], ()
    return out


def set_pile(tab, i, hidden, up):
    if not up and hidden:
        up = (hidden[-1],)
        hidden = hidden[:-1]
    t = list(tab)
    t[i] = (hidden, up)
    return tuple(t)


def safe_to_found(c, found):
    r = rank(c)
    if r <= 2:
        return True
    if red(c):
        return found[0] >= r - 1 and found[3] >= r - 1
    return found[1] >= r - 1 and found[2] >= r - 1


def auto_play(tab, found):
    """Apply safe foundation moves from the tableau until none remain."""
    changed = True
    while changed:
        changed = False
        for i, (hid, up) in enumerate(tab):
            if up:
                c = up[-1]
                if found[suit(c)] == rank(c) - 1 and safe_to_found(c, found):
                    f = list(found)
                    f[suit(c)] += 1
                    found = tuple(f)
                    tab = set_pile(tab, i, hid, up[:-1])
                    changed = True
    return tab, found


def moves(state):
    tab, found, stock, waste = state
    out = []  # (priority, new_state) - lower priority tried first

    # Tableau -> foundation
    for i, (hid, up) in enumerate(tab):
        if up:
            c = up[-1]
            if found[suit(c)] == rank(c) - 1:
                f = list(found)
                f[suit(c)] += 1
                out.append((0 if len(up) == 1 and hid else 1,
                            (set_pile(tab, i, hid, up[:-1]), tuple(f), stock, waste)))

    # Tableau -> tableau
    for i, (hid, up) in enumerate(tab):
        if not up:
            continue
        for k in range(len(up)):
            seq = up[k:]
            head = seq[0]
            whole = k == 0
            if whole:
                if not hid and rank(head) == 13:
                    continue  # king already at the base of a column
                useful = True
            else:
                # Partial move: only if it frees a card for the foundation.
                under = up[k - 1]
                useful = found[suit(under)] == rank(under) - 1
            if not useful:
                continue
            moved_to_empty = False
            for j, (hid2, up2) in enumerate(tab):
                if j == i:
                    continue
                if up2:
                    ok = fits_on(head, up2[-1])
                elif not hid2:
                    ok = rank(head) == 13 and not moved_to_empty
                    if ok:
                        moved_to_empty = True
                else:
                    ok = False
                if ok:
                    t = set_pile(tab, i, hid, up[:k])
                    t = set_pile(t, j, hid2, up2 + seq)
                    pri = 2 if (whole and hid) else 4
                    out.append((pri, (t, found, stock, waste)))

    # Talon -> foundation / tableau
    for s, w in talon_positions(stock, waste):
        c = w[-1]
        w2 = w[:-1]
        if found[suit(c)] == rank(c) - 1:
            f = list(found)
            f[suit(c)] += 1
            out.append((1, (tab, tuple(f), s, w2)))
        moved_to_empty = False
        for j, (hid2, up2) in enumerate(tab):
            if up2:
                ok = fits_on(c, up2[-1])
            elif not hid2:
                ok = rank(c) == 13 and not moved_to_empty
                if ok:
                    moved_to_empty = True
            else:
                ok = False
            if ok:
                out.append((3, (set_pile(tab, j, hid2, up2 + (c,)), found, s, w2)))

    # Foundation -> tableau (lets a card hold another; tried last)
    for su in range(4):
        r = found[su]
        if r < 3:
            continue
        c = su * 13 + r - 1
        for j, (hid2, up2) in enumerate(tab):
            if up2 and fits_on(c, up2[-1]):
                f = list(found)
                f[su] -= 1
                out.append((5, (set_pile(tab, j, hid2, up2 + (c,)), tuple(f), stock, waste)))
                break

    out.sort(key=lambda m: m[0])
    return [m[1] for m in out]


def normalize(state):
    tab, found, stock, waste = state
    tab, found = auto_play(tab, found)
    return (tab, found, stock, waste)


def key(state):
    tab, found, stock, waste = state
    # Columns are interchangeable for solvability; waste/stock split matters
    # only through the combined talon order and where the split is.
    return (tuple(sorted(tab)), found, stock, waste)


def solve(deck, limit=NODE_LIMIT):
    tab = []
    k = 0
    for i in range(7):
        cards = tuple(deck[k:k + i + 1])
        k += i + 1
        tab.append((cards[:-1], cards[-1:]))
    start = normalize((tuple(tab), (0, 0, 0, 0), tuple(deck[28:]), ()))

    seen = set()
    stack = [start]
    nodes = 0
    while stack:
        st = stack.pop()
        if st[1] == (13, 13, 13, 13):
            return True
        kk = key(st)
        if kk in seen:
            continue
        seen.add(kk)
        nodes += 1
        if nodes > limit:
            return None
        # Every card face up and talon empty -> trivially won.
        if not st[2] and not st[3] and all(not h for h, _ in st[0]):
            return True
        nxt = [normalize(m) for m in moves(st)]
        stack.extend(reversed(nxt))
    return False


def work(seed):
    rng = random.Random(seed)
    deck = list(range(52))
    rng.shuffle(deck)
    res = solve(deck, NODE_LIMIT)
    return seed, deck, res


def main():
    global NODE_LIMIT
    count = int(sys.argv[1])
    out_path = sys.argv[2]
    if len(sys.argv) > 3:
        NODE_LIMIT = int(sys.argv[3])

    found = []
    stats = {True: 0, False: 0, None: 0}
    with mp.Pool() as pool:
        for seed, deck, res in pool.imap_unordered(work, range(1, 10**9), chunksize=4):
            stats[res] += 1
            if res:
                found.append("".join(ALPHABET[c] for c in deck))
                if len(found) % 100 == 0:
                    print(f"{len(found)} won / {stats}", file=sys.stderr, flush=True)
            if len(found) >= count:
                pool.terminate()
                break
    with open(out_path, "w") as f:
        f.write("\n".join(found[:count]) + "\n")
    print(f"done: {stats}", file=sys.stderr)


if __name__ == "__main__":
    main()
