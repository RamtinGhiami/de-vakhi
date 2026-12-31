"""Makes the ten alarm tones in app/src/main/res/raw. Needs numpy and ffmpeg.

    python tools/make_sounds.py            all tones
    python tools/make_sounds.py bell birds only these
    python tools/make_sounds.py --check    only measure the files that exist

Every tone is written into a circular buffer: whatever rings past the end continues at the
beginning, so the loop has no seam. The random generators have fixed seeds, so a run always
gives the same sound.
"""

import subprocess
import sys
from pathlib import Path

import numpy as np

SR = 44100
PEAK = 10 ** (-1 / 20)  # -1 dBFS
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
TAU = 2 * np.pi


# --- building blocks -------------------------------------------------------------------------


def seconds(s):
    return np.arange(int(round(s * SR))) / SR


def silence(s):
    return np.zeros(int(round(s * SR)))


def add(buf, at, sound, gain=1.0):
    """Mixes sound into buf at the given second; the tail wraps around to the start."""
    start = int(round(at * SR))
    np.add.at(buf, (start + np.arange(len(sound))) % len(buf), sound * gain)


def edges(sound, attack=0.004, release=0.01):
    """Short raised-cosine ends, so that nothing starts or stops with a click."""
    out = sound.copy()
    a, r = max(1, int(attack * SR)), max(1, int(release * SR))
    out[:a] *= 0.5 - 0.5 * np.cos(np.pi * np.arange(a) / a)
    out[-r:] *= 0.5 + 0.5 * np.cos(np.pi * np.arange(1, r + 1) / r)
    return out


def band_noise(rng, n, low, high):
    """Noise between two frequencies. Made in the frequency domain, so it is circular too."""
    f = np.fft.rfftfreq(n, 1 / SR)
    shape = 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4)
    noise = np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) * shape, n)
    return noise / np.abs(noise).max()


def lowpass(sound, cut):
    f = np.fft.rfftfreq(len(sound), 1 / SR)
    return np.fft.irfft(np.fft.rfft(sound) / (1 + (f / cut) ** 4), len(sound))


def reverb(buf, rng, length, mix, cut=5000):
    """A room made of decaying noise, convolved around the circle."""
    t = seconds(length)
    room = np.zeros(len(buf))
    room[: len(t)] = rng.standard_normal(len(t)) * np.exp(-5 * t / length)
    room = lowpass(room, cut)
    room /= np.sqrt(np.sum(room**2))
    wet = np.fft.irfft(np.fft.rfft(buf) * np.fft.rfft(room), len(buf))
    return buf + mix * wet


def drive(buf, amount):
    """Soft clipping: brings the average level closer to the peak, so the tone sounds louder."""
    return np.tanh(buf / np.abs(buf).max() * amount)


def sweep(freqs):
    """Phase of an oscillator that follows the given frequency curve."""
    return TAU * np.cumsum(freqs) / SR


def partials(freq, length, table):
    """Struck-bar or bell tone; table holds (ratio, level, decay time) of each partial."""
    t = seconds(length)
    out = np.zeros(len(t))
    for ratio, level, decay in table:
        if freq * ratio < 16000:
            out += level * np.sin(TAU * freq * ratio * t) * np.exp(-t / decay)
    return edges(out, 0.002, 0.03)


def midi(note):
    return 440 * 2 ** ((note - 69) / 12)


# --- tones -----------------------------------------------------------------------------------


def sunrise():
    rng = np.random.default_rng(1)
    buf = silence(18)
    # Three swells of a D pentatonic chord, each one higher than the last.
    chords = [(50, 57, 62, 66), (54, 62, 66, 69), (57, 66, 69, 74)]
    for i, chord in enumerate(chords):
        t = seconds(7)
        swell = np.minimum(1, t / 2.4) ** 2 * np.minimum(1, (7 - t) / 3.4) ** 1.5
        for note in chord:
            f = midi(note)
            for cents in (-6, 0, 7):
                phase = TAU * f * 2 ** (cents / 1200) * t + rng.uniform(0, TAU)
                voice = sum(np.sin(k * phase) / k**2.0 for k in (1, 2, 3, 4))
                add(buf, i * 6, voice * swell, 0.055)
    chime = [(1, 1, 0.9), (2, 0.45, 0.6), (3.01, 0.22, 0.3), (5.4, 0.08, 0.12)]
    melody = [62, 66, 69, 71, 74, 66, 69, 74, 76, 78, 69, 74, 78, 81, 86]
    for i, note in enumerate(melody):
        at = 0.5 + (i // 5) * 6 + (i % 5) * 0.75
        add(buf, at, partials(midi(note), 3.2, chime), 0.30 + 0.015 * i)
        add(buf, at + 0.375, partials(midi(note), 2.4, chime), 0.09)
    return drive(reverb(buf, rng, 1.8, 0.45), 1.3)


def chirp(length, start, end, bend=0.0, wobble=0.0, rate=0.0):
    """One bird note: a whistle that glides from start to end Hz, with an optional warble."""
    t = seconds(length)
    x = t / length
    f = start + (end - start) * x + bend * np.sin(np.pi * x) + wobble * np.sin(TAU * rate * t)
    phase = sweep(f)
    tone = np.sin(phase) + 0.18 * np.sin(2 * phase)
    return edges(tone * np.sin(np.pi * np.minimum(1, x * 1.02)) ** 0.7, 0.003, 0.008)


def birds():
    rng = np.random.default_rng(2)
    n = 16
    buf = silence(n)
    # Sparrows: loose groups of short, sharp chirps.
    for i in range(20):
        at = i * 0.8 + rng.uniform(0, 0.35)
        base, level = rng.uniform(3000, 4300), rng.uniform(0.2, 0.5)
        for j in range(rng.integers(2, 6)):
            note = chirp(rng.uniform(0.05, 0.09), base * 1.25, base * 0.85, rng.uniform(300, 900))
            add(buf, at + j * rng.uniform(0.12, 0.16), note, level)
    # A thrush near the window: the same whistled phrase four times, each with another ending.
    endings = [(2500, 3100), (3100, 2300), (2300, 3500), (3500, 2700)]
    for i, (a, b) in enumerate(endings):
        at = 0.6 + i * 4
        add(buf, at, chirp(0.26, 2150, 2350, 120), 0.8)
        add(buf, at + 0.32, chirp(0.20, 2750, 2700, 200), 0.85)
        add(buf, at + 0.58, chirp(0.42, a, b, 0, 130, 24), 0.9)
    # A finch with a trill.
    for at in (2.7, 6.4, 10.6, 14.3):
        for j in range(13):
            add(buf, at + j * 0.062, chirp(0.045, 4900 - j * 60, 3700, 300), 0.18 + 0.022 * j)
    buf = reverb(buf, rng, 0.9, 0.3, 7000)
    air = band_noise(rng, len(buf), 250, 1500) * 0.07
    leaves = band_noise(rng, len(buf), 3000, 7000) * 0.03
    breeze = 1 + 0.5 * np.sin(TAU * 2 * seconds(n) / n)
    return drive(buf / np.abs(buf).max() + (air + leaves) * breeze, 1.6)


def pluck(rng, freq, length, decay, soft=0.3):
    """Karplus-Strong string: a burst of noise that runs around a loop and loses its highs."""
    period = int(SR / freq - soft)
    count = int(length * SR)
    y = np.zeros(count + 2 * period + 2)
    burst = lowpass(rng.uniform(-1, 1, period + 1), 7000)
    y[: period + 1] = burst - burst.mean()
    loss = 10 ** (-3 / (decay * freq))
    pos = period + 1
    # Each round only needs the round before it, so a whole period is computed at once.
    while pos < count + period:
        a = y[pos - period : pos]
        b = y[pos - period - 1 : pos - 1]
        y[pos : pos + period] = loss * ((1 - soft) * a + soft * b)
        pos += period
    # The loop length is a whole number of samples; resampling puts the note in tune.
    ratio = freq * (period + soft) / SR
    out = np.interp(np.arange(int(count / max(1, ratio)) - 2) * ratio, np.arange(count), y[:count])
    return edges(out, 0.0008, 0.05)


def santur():
    rng = np.random.default_rng(3)
    # The scale of shur on D, in cents; the second degree is the quarter-tone E koron.
    scale = [0, 145, 300, 500, 700, 800, 1000]

    def pitch(degree):
        octave, step = divmod(degree, 7)
        return midi(62) * 2 ** (octave + scale[step] / 1200)

    beat = 0.2
    # (degree, beats, tremolo): question, answer, then the run down to the tonic.
    tune = [
        (3, 2, 0), (4, 1, 0), (3, 2, 0), (2, 1, 0), (3, 6, 1),
        (4, 2, 0), (5, 1, 0), (4, 2, 0), (3, 1, 0), (2, 6, 1),
        (7, 2, 0), (6, 1, 0), (5, 2, 0), (4, 1, 0), (5, 2, 0), (4, 1, 0), (3, 3, 1),
        (4, 1, 0), (3, 1, 0), (2, 1, 0), (3, 1, 0), (2, 1, 0), (1, 1, 0), (0, 6, 1),
        (0, 2, 0), (2, 1, 0), (3, 2, 0), (4, 1, 0), (7, 6, 1),
        (6, 1, 0), (5, 1, 0), (4, 1, 0), (3, 1, 0), (2, 1, 0), (1, 1, 0), (0, 6, 1),
    ]
    total = sum(beats for _, beats, _ in tune) * beat
    buf = silence(total)

    def hit(at, degree, level, decay=2.2):
        # Every santur note is a course of strings that are never exactly in tune.
        f = pitch(degree)
        for cents in (-4, 0, 5):
            add(buf, at, pluck(rng, f * 2 ** (cents / 1200), 1.8, decay), level)

    at = 0.0
    for degree, beats, tremolo in tune:
        if tremolo:
            strokes = beats * 3
            for i in range(strokes):
                x = i / strokes
                level = 0.85 if i == 0 else 0.3 + 0.3 * np.sin(np.pi * x)
                hit(at + i * beat / 3 + rng.uniform(0, 0.004), degree, level, 1.2)
        else:
            hit(at, degree, 0.9)
        at += beats * beat
    # The open bass string marks every bar of six.
    for bar in range(int(round(total / (6 * beat)))):
        hit(bar * 6 * beat, -7, 0.55, 2.5)
        hit((bar * 6 + 3) * beat, -4, 0.3, 2.0)
    return drive(reverb(buf, rng, 1.1, 0.28, 6000), 2.0)


def bell():
    rng = np.random.default_rng(4)
    metal = [
        (1.0, 0.7, 0.5), (1.47, 0.5, 0.35), (2.09, 0.9, 0.45), (2.56, 0.6, 0.3),
        (3.39, 0.7, 0.2), (4.08, 0.4, 0.15), (5.18, 0.35, 0.1), (6.7, 0.2, 0.06),
    ]
    stroke = partials(830, 1.8, metal)
    clapper = band_noise(rng, int(0.012 * SR), 2000, 7000)
    stroke[: len(clapper)] += edges(clapper, 0.0005, 0.008) * 0.8
    buf = silence(14)
    # The electric hammer: 15 strokes a second, long enough to annoy, then a breath.
    for burst in range(4):
        for i in range(39):
            at = burst * 3.5 + i / 15 + rng.uniform(0, 0.003)
            add(buf, at, stroke, rng.uniform(0.75, 1.0))
    return drive(reverb(buf, rng, 0.7, 0.25, 6000), 2.2)


def digital():
    buf = silence(14)
    t = seconds(0.075)
    tone = sum(np.sin(TAU * 2050 * k * t) / k for k in (1, 3, 5, 7))
    beep = edges(tone, 0.001, 0.002)
    for second in range(14):
        for i in range(4):
            add(buf, second + i * 0.13, beep)
    return buf


def crow(rng, pitch=1.0):
    """Ghoo-ghooli-ghoo-ghoo: a harsh harmonic voice whose pitch follows four syllables."""
    # (seconds, start Hz, middle Hz, end Hz, level, gap after)
    syllables = [
        (0.20, 430, 610, 560, 0.75, 0.05), (0.15, 600, 720, 660, 0.8, 0.04),
        (0.34, 640, 860, 780, 0.95, 0.05), (1.15, 760, 880, 430, 1.0, 0.0),
    ]
    parts = []
    for length, a, b, c, level, gap in syllables:
        t = seconds(length)
        x = t / length
        f = np.interp(x, [0, 0.3, 0.6, 1], [a, b, b * 0.96, c]) * pitch
        f = f * (1 + 0.012 * np.sin(TAU * 27 * t))
        phase = sweep(f)
        voice = np.zeros(len(t))
        for k in range(1, 16):
            fk = f * k
            # An open beak: resonances near 1.1, 2.3 and 3.6 kHz.
            formant = sum(
                g / (1 + ((fk - centre) / width) ** 2)
                for centre, width, g in ((1100, 350, 1.0), (2300, 450, 0.85), (3600, 700, 0.45))
            )
            voice += np.sin(k * phase + 0.4 * k * k) * formant * (fk < 9000)
        # The rasp of the throat: half the pitch, plus breath.
        voice *= 1 + 0.28 * np.sin(phase / 2)
        voice += band_noise(rng, len(t), 1500, 5000) * 0.22 * np.abs(voice).max()
        envelope = np.interp(x, [0, 0.08, 0.7, 1], [0, 1, 0.85, 0])
        parts += [edges(voice * envelope, 0.004, 0.02) * level, silence(gap)]
    out = np.concatenate(parts)
    return out / np.abs(out).max()


def rooster():
    rng = np.random.default_rng(5)
    buf = silence(15)
    add(buf, 0.15, crow(rng, 1.0))
    add(buf, 5.2, crow(rng, 1.07))
    add(buf, 10.1, crow(rng, 0.95))
    # Another yard answers from far away.
    for at, pitch in ((2.8, 1.16), (7.8, 0.88), (12.7, 1.12)):
        far = np.concatenate([crow(rng, pitch), silence(0.3)])
        add(buf, at, lowpass(far, 2600), 0.32)
    return drive(reverb(buf, rng, 0.9, 0.25, 4500), 1.8)


def marimba():
    rng = np.random.default_rng(6)
    eighth = 60 / 138 / 2
    bar_tone = [(1, 1, 0.32), (3.93, 0.38, 0.09), (9.4, 0.12, 0.03)]
    bass_tone = [(1, 1, 0.45), (2, 0.35, 0.3), (3.93, 0.25, 0.1)]
    # C major pentatonic, one string per bar, one letter per eighth; "." is a rest.
    notes = dict(zip("cdegaCDEGA", (72, 74, 76, 79, 81, 84, 86, 88, 91, 93)))
    tune = [
        "e.gC.gC.", "a.CE.CD.", "D.CaCag.", "g.ag.edc",
        "e.gC.gE.", "a.CE.GE.", "GEDCDCag", "a.gaC.C.",
    ]
    roots = [48, 53, 50, 55, 48, 53, 55, 48]
    buf = silence(len(tune) * 8 * eighth)
    for bar, line in enumerate(tune):
        start = bar * 8 * eighth
        for i, letter in enumerate(line):
            if letter != ".":
                level = 0.75 if i % 4 else 0.95
                add(buf, start + i * eighth, partials(midi(notes[letter]), 1.0, bar_tone), level)
                if bar >= 4:
                    # In the second half a lower voice joins in.
                    add(buf, start + i * eighth, partials(midi(notes[letter] - 12), 1.0, bar_tone), 0.45)
        root = roots[bar]
        for i, step in ((0, 0), (3, 7), (6, 12)):
            add(buf, start + i * eighth, partials(midi(root + step), 1.2, bass_tone), 0.6)
        for i in range(8):
            shake = band_noise(rng, int(0.05 * SR), 5000, 9000) * np.exp(-seconds(0.05) / 0.015)
            add(buf, start + i * eighth, edges(shake), 0.10 if i % 2 else 0.05)
    return drive(reverb(buf, rng, 0.6, 0.18), 1.7)


def drums():
    rng = np.random.default_rng(7)

    def dum():
        # The heavy stick. The upper modes keep it audible on a small phone speaker.
        t = seconds(0.6)
        phase = sweep(78 + 70 * np.exp(-t / 0.035))
        out = np.sin(phase) * np.exp(-t / 0.17)
        for ratio, level, decay in ((1.59, 0.6, 0.11), (2.3, 0.5, 0.08), (3.6, 0.4, 0.05), (5.9, 0.25, 0.03)):
            out += level * np.sin(ratio * phase) * np.exp(-t / decay)
        out += band_noise(rng, len(t), 400, 2500) * np.exp(-t / 0.012) * 0.9
        return edges(out, 0.001, 0.05)

    def tek():
        # The thin switch on the other skin.
        t = seconds(0.16)
        out = band_noise(rng, len(t), 1800, 6500) * np.exp(-t / 0.018)
        out += 0.5 * np.sin(TAU * 620 * t) * np.exp(-t / 0.03)
        return edges(out, 0.0005, 0.03)

    eighth = 0.175
    # D = heavy with accent, d = heavy, t = switch, "," = soft switch, r = quick roll.
    phrase = ["Dtttdt", "Dtttdt", "D,tddt", "Dtttdr", "Dtddtt", "Dtddtt", "DDtDDt", "Drrrrr"]
    bars = phrase + phrase[:7] + ["DdDdDr"]
    buf = silence(len(bars) * 6 * eighth)
    for bar, pattern in enumerate(bars):
        for i, letter in enumerate(pattern):
            at = (bar * 6 + i) * eighth
            if letter == "D":
                add(buf, at, dum(), 1.0)
                add(buf, at, tek(), 0.5)
            elif letter == "d":
                add(buf, at, dum(), 0.65)
            elif letter == "r":
                for j in range(3):
                    add(buf, at + j * eighth / 3, tek(), 0.45 + 0.1 * j)
            else:
                add(buf, at, tek(), 0.55 if letter == "t" else 0.3)
    return drive(reverb(buf, rng, 0.5, 0.2, 4000), 2.4)


def siren():
    # Slow wails, then twice as fast, each with a second horn a fourth above.
    rates = [1.0] * 6 + [0.5] * 12
    curves = []
    for length in rates:
        x = seconds(length) / length
        curves.append(700 + 850 * (0.5 - 0.5 * np.cos(TAU * x)) ** 0.8)
    f = np.concatenate(curves)
    phase = sweep(f)
    second = sweep(f * 4 / 3)
    horn = sum(np.sin(k * phase) / k for k in (1, 2, 3, 4, 5))
    horn += 0.6 * sum(np.sin(k * second) / k for k in (1, 2, 3))
    return drive(horn, 1.8)


def chaos():
    n = 16 * SR
    gate = seconds(16)

    def layer(sound, gain, start=0.0, end=16.0):
        sound = np.resize(sound / np.abs(sound).max(), n)
        ramp = np.clip((gate - start) / 0.02, 0, 1) * np.clip((end - gate) / 0.02, 0, 1)
        return sound * gain * ramp

    drum, horn, metal = drums(), siren(), bell()
    mix = layer(drum, 0.9)
    mix += layer(metal, 0.4, 0, 2.8) + layer(metal, 0.4, 7, 9.8) + layer(metal, 0.4, 12, 16)
    mix += layer(horn, 0.35, 3, 7) + layer(np.roll(horn, -6 * SR), 0.45, 10, 16)
    mix += layer(rooster(), 0.75, 0, 14)
    mix += layer(digital(), 0.35, 4, 12)
    # A slide whistle, because it should also be a little silly.
    for at in (2.4, 9.0, 13.5):
        add(mix, at, chirp(0.9, 700, 2600, 0, 60, 9), 0.5)
    return drive(mix, 2.2)


TONES = {f.__name__: f for f in (
    sunrise, birds, santur, bell, digital, rooster, marimba, drums, siren, chaos,
)}


# --- files -----------------------------------------------------------------------------------


def to_loop(sound):
    """Puts the seam at the quietest moment near it and rounds its edges.

    Android's player may leave a tiny gap when it starts over, which is only inaudible in a pause.
    """
    window = int(0.02 * SR)
    reach = int(0.6 * SR)
    around = np.concatenate([sound[-reach:], sound[: window]]) ** 2
    energy = np.convolve(around, np.ones(window), "valid")
    # With equal silence everywhere the latest moment wins: right before the first note.
    quiet = len(energy) - 1 - int(np.argmin(energy[::-1]))
    sound = np.roll(sound, reach - quiet - window // 2)
    return edges(sound, 0.004, 0.004)


def encode(sound, path):
    pcm = (np.clip(sound, -1, 1) * 32767).astype("<i2").tobytes()
    subprocess.run(
        ["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", "-",
         "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
         "-c:a", "libvorbis", "-q:a", "4", str(path)],
        input=pcm, check=True,
    )


def decode(path):
    raw = subprocess.run(
        ["ffmpeg", "-v", "error", "-i", str(path), "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
        capture_output=True, check=True,
    ).stdout
    return np.frombuffer(raw, "<f4").astype(float)


def make(key):
    sound = TONES[key]()
    assert np.isfinite(sound).all(), key
    sound = to_loop(sound - sound.mean())
    path = OUT / f"{key}.ogg"
    gain = PEAK / np.abs(sound).max()
    # Vorbis moves the peaks a little, so the level is corrected on the decoded file.
    for _ in range(8):
        encode(sound * gain, path)
        peak = np.abs(decode(path)).max()
        if 0.98 * PEAK <= peak <= PEAK:
            break
        gain *= 0.99 * PEAK / peak


def check(key):
    path = OUT / f"{key}.ogg"
    sound = decode(path)
    length = len(sound) / SR
    peak = np.abs(sound).max()
    rms = np.sqrt(np.mean(sound**2))
    jump = abs(sound[0] - sound[-1])
    good = 12 <= length <= 20 and 0.84 <= peak <= 0.9 and np.isfinite(sound).all() and jump < 0.02
    print(
        f"{key:9} {length:6.2f} s  peak {20 * np.log10(peak):6.2f} dBFS  "
        f"rms {20 * np.log10(rms):6.2f} dBFS  jump {jump:.4f}  "
        f"{path.stat().st_size / 1024:6.1f} KB  {'ok' if good else 'BAD'}"
    )
    return good


def main():
    names = [a for a in sys.argv[1:] if not a.startswith("-")] or list(TONES)
    OUT.mkdir(parents=True, exist_ok=True)
    if "--check" not in sys.argv:
        for key in names:
            make(key)
    results = [check(key) for key in names]
    total = sum((OUT / f"{key}.ogg").stat().st_size for key in names)
    print(f"total     {total / 1024 / 1024:.2f} MB")
    sys.exit(0 if all(results) and total < 2.5 * 1024 * 1024 else 1)


if __name__ == "__main__":
    main()
