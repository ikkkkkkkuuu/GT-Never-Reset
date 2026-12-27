"""Build the three GTNR collider rings and their common control room. Requires Python 3.10+."""

from math import atan2, cos, hypot, sin, tau
from pathlib import Path
from struct import pack


OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/gtneverreset/multiblock"
HEIGHT = 11
CONTROLLER = (142, 4, 39)


def control_room():
    cells = {}
    cx, cy, front = CONTROLLER
    for z in range(front, front + 8):
        for y in range(HEIGHT):
            for x in range(cx - 5, cx + 6):
                u, v = abs(x - cx), abs(y - 5)
                if u + v > 8:
                    continue
                if z == front and u <= 3 and abs(y - cy) <= 2:
                    symbol = "H"
                elif max(u, v) == 5:
                    symbol = "B" if z in (front, front + 7) else "A"
                elif u + v == 8:
                    symbol = "G"
                elif z in (front, front + 7):
                    symbol = "E" if y == 7 and u < 4 else "F"
                elif v == 0:
                    symbol = "D"
                else:
                    symbol = "C" if u == 3 else "A"
                cells[x, y, z] = symbol
    cells[CONTROLLER] = "~"
    return cells


def section(u, v, station):
    """Twin evacuated channels, magnet yokes, observation strips and raised service ribs."""
    if station <= 1 and (v == 5 or u == 4 or u + v == 8):
        return "B" if station == 1 else "A"
    if max(u, v) > 4 or u + v > 7:
        return None
    if u == 1 and v == 0:
        return "D"
    if u == 4:
        return ("G", "E", "A", "B")[v]
    if v == 4:
        return ("A", "B", "C", "A")[u]
    if u == 3 or v == 3:
        return "C"
    return "F"


def ring(cx, cz, radius, supports):
    cells = {}
    spacing = tau * radius / supports
    for dx in range(-radius - 4, radius + 5):
        for dz in range(-radius - 4, radius + 5):
            u = abs(round(hypot(dx, dz)) - radius)
            if u > 4:
                continue
            phase = atan2(dz, dx) * supports / tau
            station = round(abs(phase - round(phase)) * spacing)
            for y in range(HEIGHT):
                symbol = section(u, abs(y - 5), station)
                if symbol:
                    cells[cx + dx, y, cz + dz] = symbol
    return cells


def transfer(cells, start, end, *, along_x):
    """A smaller shielded link with support collars every sixteen blocks."""
    x, z = start
    length = end - (x if along_x else z)
    for i in range(length + 1):
        for u in range(-3, 4):
            for v in range(-3, 4):
                if abs(u) + abs(v) > 4:
                    continue
                if max(abs(u), abs(v)) == 3:
                    if i % 16 > 1:
                        continue
                    symbol = "B"
                elif u == v == 0:
                    symbol = "D"
                elif abs(u) == 2 and v == 0:
                    symbol = "G"
                else:
                    symbol = "A" if max(abs(u), abs(v)) == 2 else "F"
                pos = (x + i, 5 + v, z + u) if along_x else (x + u, 5 + v, z + i)
                cells.setdefault(pos, symbol)


def pieces():
    yield "entry", "ABCDEFG", (137, 39), (11, 8), control_room()

    small = ring(188, 66, 27, 8)
    transfer(small, (148, 40), 188, along_x=True)
    yield "small", "ABCDEFG", (148, 35), (72, 63), small

    medium = ring(102, 152, 59, 16)
    transfer(medium, (161, 66), 152, along_x=False)
    yield "medium", "IJKLMNO", (39, 66), (127, 150), medium

    center, radius, supports = 127, 123, 32
    large = ring(center, center, radius, supports)
    # Replace the top and bottom centre of each main ring support with a manipulator.
    for i in range(supports):
        angle = tau * i / supports
        x, z = center + round(radius * cos(angle)), center + round(radius * sin(angle))
        for y in (0, HEIGHT - 1):
            assert large[x, y, z] == "A"
            large[x, y, z] = "W"
    transfer(large, (43, 152), 217, along_x=False)
    yield "large", "PQRSTUV", (0, 0), (255, 255), large


def encode(rows):
    # MBS1 indexes a common string table. Each layer represents depth, then rows run top to bottom.
    unique_rows = dict.fromkeys(bytes(row) for row in rows)
    table = {row: index for index, row in enumerate(unique_rows)}
    data = bytearray(pack(">4sI", b"MBS1", len(table)))
    for row in table:
        data.extend(pack(">I", len(row)))
        data.extend(row)
    data.extend(pack(">I", len(rows) // HEIGHT))
    for i in range(0, len(rows), HEIGHT):
        data.extend(pack(">I", HEIGHT))
        for row in rows[i:i + HEIGHT]:
            data.extend(pack(">I", table[bytes(row)]))
    return data


def main():
    occupied = set()
    for name, symbols, (left, front), (width, depth), cells in pieces():
        # Crossings keep the previous tier in place when a new ring is installed.
        for pos in occupied.intersection(cells):
            del cells[pos]
        occupied.update(cells)
        palette = str.maketrans("ABCDEFG", symbols)
        rows = [bytearray(b" " * width) for _ in range(depth * HEIGHT)]
        for (x, y, z), symbol in cells.items():
            assert left <= x < left + width and front <= z < front + depth and 0 <= y < HEIGHT
            rows[(z - front) * HEIGHT + y][x - left] = ord(symbol.translate(palette))
        extra = {"entry": "H~", "large": "W"}.get(name, "")
        assert set(cells.values()) == set("ABCDEFG" + extra)
        (OUTPUT / f"three_ring_collider_{name}.mbs").write_bytes(encode(rows))
        x, y, z = CONTROLLER
        print(f"{name:6}  {width} x {HEIGHT} x {depth}  offset {(x - left, y, z - front)}  {len(cells):,} cells")


if __name__ == "__main__":
    main()
