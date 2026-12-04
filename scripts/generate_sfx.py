#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Astro Blaster.
- 24 SFX in app/src/main/assets/sfx/ peak-normalized to -0.7 dB.
- 4 BGM tracks in app/src/main/assets/music/ peak-normalized to -6.0 dB.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    phase = (t * freq) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def saw_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * ((t * freq) % 1.0) - 1.0


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def pulse_sweep(
    f_start: float,
    f_end: float,
    dur_sec: float,
    duty: float = 0.25,
    exp_curve: bool = True,
) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = np.cumsum(freq / SR) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def chip_noise(dur_sec: float, step_div: int = 4, seed: int = 1979) -> np.ndarray:
    n = int(round(dur_sec * SR))
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    rng = np.random.default_rng(seed)
    div = max(1, int(step_div))
    m = (n + div - 1) // div
    raw = np.where(rng.random(m) >= 0.5, 1.0, -1.0)
    return np.repeat(raw, div)[:n]


def adsr_env(n: int, attack_s: float = 0.003, decay_s: float = 0.04, sustain: float = 0.5, release_s: float = 0.025) -> np.ndarray:
    env = np.ones(n, dtype=np.float64) * sustain
    a_n = min(n, max(1, int(round(attack_s * SR))))
    d_n = min(max(0, n - a_n), int(round(decay_s * SR)))
    r_n = min(n, max(1, int(round(release_s * SR))))
    env[:a_n] = np.linspace(0.0, 1.0, a_n)
    if d_n > 0:
        env[a_n : a_n + d_n] = np.linspace(1.0, sustain, d_n)
    env[-r_n:] *= np.linspace(1.0, 0.0, r_n)
    return env


def make_seamless_loop(buf: np.ndarray, fade_sec: float = 0.04) -> np.ndarray:
    fade_n = min(len(buf) // 4, int(round(fade_sec * SR)))
    if fade_n <= 4:
        return buf
    w = np.linspace(0.0, 1.0, fade_n)
    head = buf[:fade_n] * w + buf[-fade_n:] * (1.0 - w)
    out = buf.copy()
    out[:fade_n] = head
    return out[:-fade_n]


def place(buf: np.ndarray, src: np.ndarray, start_sec: float, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf) or idx + len(src) <= 0:
        return
    s0 = max(0, -idx)
    d0 = max(0, idx)
    count = min(len(src) - s0, len(buf) - d0)
    if count > 0:
        buf[d0 : d0 + count] += src[s0 : s0 + count] * gain


def save_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = samples.astype(np.float64) - np.mean(samples)
    peak = np.max(np.abs(x))
    if peak > 1e-9:
        x = x * (target_peak / peak)
    pcm = np.clip(np.round(x * 32767.0), -32767, 32767).astype("<i2")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def midi_to_hz(midi: float) -> float:
    return 440.0 * (2.0 ** ((midi - 69.0) / 12.0))


def synth_all_sfx() -> None:
    # 1 & 2: Howard Delman 555-timer adaptive Heartbeat pulses
    for name, f0, f1 in [("heartbeat_lo", 74.0, 48.0), ("heartbeat_hi", 98.0, 66.0)]:
        dur = 0.095
        t = t_axis(dur)
        w = sine_sweep(f0, f1, dur) * 0.85 + triangle_wave(f0 * 0.5, dur) * 0.25
        env = np.exp(-t * 28.0) * adsr_env(len(t), 0.002, 0.02, 0.6, 0.02)
        save_wav(os.path.join(SFX_DIR, f"{name}.wav"), lowpass(w * env, 420.0), SFX_PEAK)

    # 3: Thruster loop (filtered white-noise rocket rumble)
    dur = 0.90
    noise = chip_noise(dur, step_div=2, seed=1979)
    rumble = bandpass(noise, 75.0, 680.0, order=2) * 0.85 + lowpass(noise, 180.0) * 0.45
    save_wav(os.path.join(SFX_DIR, "thruster_loop.wav"), make_seamless_loop(rumble, 0.06), SFX_PEAK)

    # 4: Large saucer NE566 VCO warble loop
    dur = 0.64
    t = t_axis(dur)
    lfo = 240.0 + 75.0 * np.sin(2.0 * np.pi * (t * 6.25))
    ph = 2.0 * np.pi * np.cumsum(lfo) / SR
    w = np.sin(ph) * 0.65 + np.sign(np.sin(ph)) * 0.25
    save_wav(os.path.join(SFX_DIR, "saucer_large_loop.wav"), make_seamless_loop(lowpass(w, 1600.0), 0.04), SFX_PEAK)

    # 5: Small saucer frantic high VCO whine loop
    dur = 0.48
    t = t_axis(dur)
    lfo = 620.0 + 190.0 * np.sin(2.0 * np.pi * (t * 12.5))
    ph = 2.0 * np.pi * np.cumsum(lfo) / SR
    w = np.sin(ph) * 0.55 + (2.0 * ((ph / (2.0 * np.pi)) % 1.0) - 1.0) * 0.35
    save_wav(os.path.join(SFX_DIR, "saucer_small_loop.wav"), make_seamless_loop(bandpass(w, 260.0, 2600.0), 0.03), SFX_PEAK)

    # 6: Laser pulse (classic descending capacitor-discharge zip)
    dur = 0.13
    t = t_axis(dur)
    w = pulse_sweep(1380.0, 240.0, dur, duty=0.35) * 0.65 + sine_sweep(1200.0, 220.0, dur) * 0.45
    save_wav(os.path.join(SFX_DIR, "laser_pulse.wav"), w * np.exp(-t * 19.0), SFX_PEAK)

    # 7: Twin lance
    dur = 0.15
    t = t_axis(dur)
    w = pulse_sweep(1620.0, 310.0, dur, duty=0.28) * 0.55 + pulse_sweep(1215.0, 232.0, dur, duty=0.45) * 0.45
    save_wav(os.path.join(SFX_DIR, "twin_lance.wav"), w * np.exp(-t * 17.0), SFX_PEAK)

    # 8: Spread shot
    dur = 0.17
    t = t_axis(dur)
    w = pulse_sweep(1760.0, 280.0, dur, duty=0.22) * 0.55 + highpass(chip_noise(dur, 2, 101), 1100.0) * 0.28 * np.exp(-t * 28.0)
    save_wav(os.path.join(SFX_DIR, "spread_shot.wav"), w * np.exp(-t * 15.0), SFX_PEAK)

    # 9: Plasma overdrive
    dur = 0.22
    t = t_axis(dur)
    w = sine_sweep(460.0, 95.0, dur) * 0.7 + pulse_sweep(1100.0, 170.0, dur, duty=0.4) * 0.45
    save_wav(os.path.join(SFX_DIR, "plasma_overdrive.wav"), lowpass(w * np.exp(-t * 11.0), 3200.0), SFX_PEAK)

    # 10: Saucer shot
    dur = 0.14
    t = t_axis(dur)
    w = sine_sweep(980.0, 420.0, dur) * 0.65 + pulse_sweep(1450.0, 620.0, dur, duty=0.3) * 0.35
    save_wav(os.path.join(SFX_DIR, "saucer_shot.wav"), w * np.exp(-t * 18.0), SFX_PEAK)

    # 11-13: Graded asteroid explosions
    for name, dur, lp_hz, boom_f, seed in [
        ("rock_explode_large", 0.52, 820.0, 115.0, 11),
        ("rock_explode_medium", 0.32, 1350.0, 165.0, 22),
        ("rock_explode_small", 0.18, 2200.0, 240.0, 33),
    ]:
        t = t_axis(dur)
        n = lowpass(chip_noise(dur, step_div=3, seed=seed), lp_hz)
        boom = sine_sweep(boom_f, 36.0, dur)
        w = (n * 0.72 + boom * 0.45) * np.exp(-t * (5.5 / dur * 0.85))
        save_wav(os.path.join(SFX_DIR, f"{name}.wav"), w, SFX_PEAK)

    # 14: Cryo shatter (bright crystalline ice chime + crisp crackle)
    dur = 0.34
    t = t_axis(dur)
    chime = (
        np.sin(2.0 * np.pi * 1760.0 * t) * 0.45
        + np.sin(2.0 * np.pi * 2637.0 * t) * 0.35
        + np.sin(2.0 * np.pi * 3520.0 * t) * 0.25
    ) * np.exp(-t * 11.0)
    crackle = highpass(chip_noise(dur, 2, 77), 1800.0) * 0.35 * np.exp(-t * 16.0)
    save_wav(os.path.join(SFX_DIR, "cryo_shatter.wav"), chime + crackle, SFX_PEAK)

    # 15: Ferrite clang (metallic anvil ricochet)
    dur = 0.24
    t = t_axis(dur)
    clang = (
        np.sin(2.0 * np.pi * 880.0 * t) * 0.5
        + np.sin(2.0 * np.pi * 1318.5 * t) * 0.45
        + np.sin(2.0 * np.pi * 2140.0 * t) * 0.35
    ) * np.exp(-t * 14.0)
    save_wav(os.path.join(SFX_DIR, "ferrite_clang.wav"), clang, SFX_PEAK)

    # 16: Shield bounce (elastic electromagnetic deflection ping)
    dur = 0.20
    t = t_axis(dur)
    w = sine_sweep(340.0, 960.0, dur) * 0.7 + pulse_sweep(520.0, 1280.0, dur, duty=0.5) * 0.3
    save_wav(os.path.join(SFX_DIR, "shield_bounce.wav"), w * np.exp(-t * 13.0), SFX_PEAK)

    # 17: Hyperspace warp sweep
    dur = 0.42
    t = t_axis(dur)
    w = sine_sweep(180.0, 1950.0, dur) * 0.55 + pulse_sweep(1400.0, 220.0, dur, duty=0.35) * 0.45
    save_wav(os.path.join(SFX_DIR, "hyperspace_warp.wav"), w * adsr_env(len(t), 0.01, 0.1, 0.65, 0.08), SFX_PEAK)

    # 18: Nova bomb (screen-wide sub-bass EMP shockwave)
    dur = 0.75
    t = t_axis(dur)
    sub = sine_sweep(260.0, 32.0, dur) * 0.75
    wash = bandpass(chip_noise(dur, 2, 404), 220.0, 2400.0) * 0.55
    w = (sub + wash) * adsr_env(len(t), 0.005, 0.18, 0.45, 0.32)
    save_wav(os.path.join(SFX_DIR, "nova_bomb.wav"), w, SFX_PEAK)

    # 19: Mine beep
    dur = 0.09
    t = t_axis(dur)
    w = pulse_wave(1480.0, dur, 0.4) * 0.6 + np.sin(2.0 * np.pi * 1480.0 * t) * 0.4
    save_wav(os.path.join(SFX_DIR, "mine_beep.wav"), w * adsr_env(len(t), 0.002, 0.02, 0.6, 0.02), SFX_PEAK)

    # 20: Powerup pickup chord
    dur = 0.28
    buf = np.zeros(int(round(dur * SR)), dtype=np.float64)
    for idx, midi in enumerate([64, 68, 71, 76]):
        note_dur = 0.10
        nt = t_axis(note_dur)
        n_wave = pulse_wave(midi_to_hz(midi), note_dur, 0.35) * adsr_env(len(nt), 0.003, 0.03, 0.5, 0.02)
        place(buf, n_wave, idx * 0.052, 0.8)
    save_wav(os.path.join(SFX_DIR, "powerup_pickup.wav"), lowpass(buf, 3800.0), SFX_PEAK)

    # 21: Extra life 1-UP arpeggio
    dur = 0.46
    buf = np.zeros(int(round(dur * SR)), dtype=np.float64)
    for idx, midi in enumerate([64, 67, 76, 72, 74, 79]):
        note_dur = 0.09
        nt = t_axis(note_dur)
        n_wave = (pulse_wave(midi_to_hz(midi), note_dur, 0.25) * 0.65 + triangle_wave(midi_to_hz(midi), note_dur) * 0.35)
        place(buf, n_wave * adsr_env(len(nt), 0.003, 0.03, 0.55, 0.02), idx * 0.065, 0.85)
    save_wav(os.path.join(SFX_DIR, "extra_life.wav"), lowpass(buf, 4200.0), SFX_PEAK)

    # 22: Boss explode (multi-stage seismic detonation)
    dur = 1.05
    t = t_axis(dur)
    buf = np.zeros_like(t)
    for idx, offset in enumerate([0.0, 0.16, 0.32, 0.50]):
        d_sub = 0.45
        st = t_axis(d_sub)
        boom = (sine_sweep(130.0 - idx * 14.0, 30.0, d_sub) * 0.6 + lowpass(chip_noise(d_sub, 3, 500 + idx), 1100.0) * 0.65)
        place(buf, boom * np.exp(-st * 6.5), offset, 0.9)
    save_wav(os.path.join(SFX_DIR, "boss_explode.wav"), buf, SFX_PEAK)

    # 23: Player die (dramatic retro explosion)
    dur = 0.68
    t = t_axis(dur)
    n = lowpass(chip_noise(dur, 4, 888), 1150.0)
    drop = sine_sweep(240.0, 38.0, dur)
    w = (n * 0.72 + drop * 0.48) * adsr_env(len(t), 0.003, 0.15, 0.45, 0.25)
    save_wav(os.path.join(SFX_DIR, "player_die.wav"), w, SFX_PEAK)

    # 24: UI click
    dur = 0.045
    t = t_axis(dur)
    w = pulse_wave(920.0, dur, 0.4) * 0.5 + np.sin(2.0 * np.pi * 1380.0 * t) * 0.5
    save_wav(os.path.join(SFX_DIR, "ui_click.wav"), w * np.exp(-t * 58.0), SFX_PEAK)


def synth_track(
    filename: str,
    bpm: float,
    bars: int,
    lead_seq: list[int | None],
    bass_seq: list[int | None],
    arp_seq: list[int | None],
    lead_duty: float = 0.25,
) -> None:
    step_sec = 60.0 / bpm / 4.0  # 16th note
    total_steps = bars * 16
    total_dur = total_steps * step_sec
    buf = np.zeros(int(round(total_dur * SR)), dtype=np.float64)

    for step in range(total_steps):
        t0 = step * step_sec
        l_midi = lead_seq[step % len(lead_seq)]
        if l_midi is not None:
            nd = step_sec * 1.45
            nt = t_axis(nd)
            lw = pulse_wave(midi_to_hz(l_midi), nd, duty=lead_duty) * 0.55 + saw_wave(midi_to_hz(l_midi), nd) * 0.25
            place(buf, lowpass(lw, 3200.0) * adsr_env(len(nt), 0.004, 0.04, 0.55, 0.03), t0, 0.55)

        b_midi = bass_seq[step % len(bass_seq)]
        if b_midi is not None:
            nd = step_sec * 0.92
            nt = t_axis(nd)
            bw = saw_wave(midi_to_hz(b_midi), nd) * 0.5 + triangle_wave(midi_to_hz(b_midi), nd) * 0.5
            place(buf, lowpass(bw, 760.0) * adsr_env(len(nt), 0.003, 0.03, 0.65, 0.02), t0, 0.65)

        a_midi = arp_seq[step % len(arp_seq)]
        if a_midi is not None:
            nd = step_sec * 0.78
            nt = t_axis(nd)
            aw = pulse_wave(midi_to_hz(a_midi), nd, duty=0.5)
            place(buf, lowpass(aw, 2400.0) * adsr_env(len(nt), 0.002, 0.02, 0.35, 0.015), t0, 0.32)

        # Crisp Amiga drum groove (kick on 0/4/8/12, snare on 4/12, hat on offbeats).
        sub = step % 16
        if sub in (0, 8, 10):
            kd = 0.085
            kt = t_axis(kd)
            kick = sine_sweep(145.0, 42.0, kd) * np.exp(-kt * 32.0)
            place(buf, kick, t0, 0.72)
        if sub in (4, 12):
            sd = 0.095
            st = t_axis(sd)
            snare = bandpass(chip_noise(sd, 2, 300 + step), 600.0, 3200.0) * np.exp(-st * 26.0)
            place(buf, snare, t0, 0.52)
        if step % 2 == 1:
            hd = 0.035
            ht = t_axis(hd)
            hat = highpass(chip_noise(hd, 1, 700 + step), 4200.0) * np.exp(-ht * 65.0)
            place(buf, hat, t0, 0.25)

    save_wav(os.path.join(MUSIC_DIR, filename), make_seamless_loop(buf, 0.02), BGM_PEAK)


def synth_all_music() -> None:
    # 1. Title theme: heroic 16-bit Amiga synthwave space anthem (118 BPM, D minor)
    synth_track(
        "title_theme.wav",
        bpm=118.0,
        bars=4,
        lead_seq=[
            62, None, 69, None, 67, None, 65, 64, 62, None, 65, None, 69, None, 72, None,
            74, None, 72, None, 69, None, 67, 65, 64, None, 67, None, 65, None, 64, None,
        ],
        bass_seq=[
            38, 38, 50, 38, 38, 38, 50, 38, 34, 34, 46, 34, 36, 36, 48, 36,
        ],
        arp_seq=[
            50, 57, 62, 57, 50, 57, 62, 57, 46, 53, 58, 53, 48, 55, 60, 55,
        ],
        lead_duty=0.25,
    )

    # 2. Sector theme: driving Super Stardust-inspired techno/arpeggio loop (136 BPM, E minor)
    synth_track(
        "sector_theme.wav",
        bpm=136.0,
        bars=4,
        lead_seq=[
            64, None, 67, 71, 72, None, 71, 67, 69, None, 67, 64, 66, None, 67, None,
            64, None, 71, 74, 76, None, 74, 71, 72, None, 71, 69, 67, None, 66, None,
        ],
        bass_seq=[
            40, 40, 52, 40, 40, 40, 52, 40, 43, 43, 55, 43, 45, 45, 57, 45,
        ],
        arp_seq=[
            52, 55, 59, 64, 52, 55, 59, 64, 55, 59, 62, 67, 57, 60, 64, 69,
        ],
        lead_duty=0.30,
    )

    # 3. Boss theme: urgent syncopated multi-phase boss track (150 BPM, F# minor)
    synth_track(
        "boss_theme.wav",
        bpm=150.0,
        bars=4,
        lead_seq=[
            66, 66, None, 69, 73, None, 72, 69, 66, None, 69, 71, 73, 75, 76, None,
            78, 76, 75, 73, 71, None, 69, 68, 66, None, 68, 69, 71, None, 73, None,
        ],
        bass_seq=[
            42, 42, 42, 54, 42, 42, 54, 42, 40, 40, 40, 52, 44, 44, 56, 44,
        ],
        arp_seq=[
            54, 57, 61, 66, 54, 57, 61, 66, 52, 55, 59, 64, 56, 59, 63, 68,
        ],
        lead_duty=0.18,
    )

    # 4. Warp theme: fast euphoric warp-tunnel bonus track (160 BPM, A major / Mixolydian)
    synth_track(
        "warp_theme.wav",
        bpm=160.0,
        bars=4,
        lead_seq=[
            69, None, 73, 76, 81, None, 79, 76, 74, None, 76, 78, 81, None, 76, None,
            73, None, 76, 79, 81, None, 83, 81, 79, None, 76, 74, 73, None, 71, None,
        ],
        bass_seq=[
            45, 57, 45, 57, 45, 57, 45, 57, 43, 55, 43, 55, 40, 52, 40, 52,
        ],
        arp_seq=[
            57, 61, 64, 69, 57, 61, 64, 69, 55, 59, 62, 67, 52, 56, 59, 64,
        ],
        lead_duty=0.35,
    )


def main() -> None:
    synth_all_sfx()
    synth_all_music()
    print(f"Synthesized 24 SFX in {SFX_DIR} and 4 music tracks in {MUSIC_DIR}")


if __name__ == "__main__":
    main()
