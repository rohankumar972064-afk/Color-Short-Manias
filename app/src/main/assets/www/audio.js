(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});

  let ctx = null;
  let unlocked = false;
  let musicTimer = null;
  let musicStep = 0;
  let paused = false;

  const PENTATONIC = [261.63, 293.66, 329.63, 392.0, 440.0, 523.25, 587.33, 659.25];
  const MELODY = [0, 2, 4, 2, 5, 4, 3, 1, 0, 3, 4, 6, 5, 4, 2, 0];

  function getSettings() {
    return CSM.Storage.get().settings;
  }

  function ensureContext() {
    if (!ctx) {
      const AudioCtx = root.AudioContext || root.webkitAudioContext;
      if (!AudioCtx) return null;
      try {
        ctx = new AudioCtx();
      } catch (_err) {
        return null;
      }
    }
    return ctx;
  }

  function unlock() {
    unlocked = true;
    const ac = ensureContext();
    if (ac && ac.state === 'suspended') {
      ac.resume().catch(() => {});
    }
    syncMusic();
  }

  function playTone(freq, duration, type, volume, delay, freqEnd) {
    if (!getSettings().sound || !unlocked || paused) return;
    const ac = ensureContext();
    if (!ac) return;
    const now = ac.currentTime + (delay || 0);
    try {
      const osc = ac.createOscillator();
      const gain = ac.createGain();
      osc.type = type || 'sine';
      osc.frequency.setValueAtTime(freq, now);
      if (freqEnd) {
        osc.frequency.exponentialRampToValueAtTime(Math.max(40, freqEnd), now + duration);
      }
      gain.gain.setValueAtTime(0.0001, now);
      gain.gain.linearRampToValueAtTime(volume || 0.14, now + Math.min(0.014, duration * 0.2));
      gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);
      osc.connect(gain);
      gain.connect(ac.destination);
      osc.start(now);
      osc.stop(now + duration + 0.02);
    } catch (_err) {
      // Ignore oscillator scheduling errors on restricted WebViews
    }
  }

  function playPourNoise(duration) {
    if (!getSettings().sound || !unlocked || paused) return;
    const ac = ensureContext();
    if (!ac) return;
    const now = ac.currentTime;
    try {
      const length = Math.max(1, Math.floor(ac.sampleRate * duration));
      const buffer = ac.createBuffer(1, length, ac.sampleRate);
      const data = buffer.getChannelData(0);
      for (let i = 0; i < length; i++) {
        data[i] = (Math.random() * 2 - 1) * 0.35;
      }
      const src = ac.createBufferSource();
      src.buffer = buffer;

      const filter = ac.createBiquadFilter();
      filter.type = 'bandpass';
      filter.frequency.setValueAtTime(620, now);
      filter.frequency.exponentialRampToValueAtTime(1180, now + duration);
      filter.Q.value = 3.2;

      const gain = ac.createGain();
      gain.gain.setValueAtTime(0.0001, now);
      gain.gain.linearRampToValueAtTime(0.11, now + 0.04);
      gain.gain.linearRampToValueAtTime(0.09, now + duration * 0.78);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);

      src.connect(filter);
      filter.connect(gain);
      gain.connect(ac.destination);
      src.start(now);
      src.stop(now + duration + 0.02);

      // Gentle liquid bloop overtones
      playTone(420, 0.11, 'sine', 0.06, 0.03, 620);
      playTone(540, 0.11, 'sine', 0.05, Math.min(0.16, duration * 0.4), 760);
      playTone(640, 0.13, 'sine', 0.05, Math.min(0.30, duration * 0.72), 920);
    } catch (_err) {
      // Ignore
    }
  }

  function startMusicLoop() {
    if (musicTimer || !unlocked || paused || !getSettings().music) return;
    musicTimer = root.setInterval(() => {
      if (paused || !getSettings().music || !unlocked) return;
      const ac = ensureContext();
      if (!ac || ac.state !== 'running') return;
      const noteIdx = MELODY[musicStep % MELODY.length];
      const freq = PENTATONIC[noteIdx];
      const now = ac.currentTime;
      try {
        const osc = ac.createOscillator();
        const gain = ac.createGain();
        osc.type = 'triangle';
        osc.frequency.setValueAtTime(freq, now);
        gain.gain.setValueAtTime(0.0001, now);
        gain.gain.linearRampToValueAtTime(0.032, now + 0.04);
        gain.gain.exponentialRampToValueAtTime(0.0001, now + 0.65);
        osc.connect(gain);
        gain.connect(ac.destination);
        osc.start(now);
        osc.stop(now + 0.68);

        if (musicStep % 4 === 0) {
          const bass = ac.createOscillator();
          const bGain = ac.createGain();
          bass.type = 'sine';
          bass.frequency.setValueAtTime(noteIdx >= 4 ? 196 : 130.81, now);
          bGain.gain.setValueAtTime(0.0001, now);
          bGain.gain.linearRampToValueAtTime(0.028, now + 0.08);
          bGain.gain.exponentialRampToValueAtTime(0.0001, now + 1.4);
          bass.connect(bGain);
          bGain.connect(ac.destination);
          bass.start(now);
          bass.stop(now + 1.45);
        }
      } catch (_err) {
        // Ignore
      }
      musicStep++;
    }, 520);
  }

  function stopMusicLoop() {
    if (musicTimer) {
      root.clearInterval(musicTimer);
      musicTimer = null;
    }
  }

  function syncMusic() {
    if (getSettings().music && unlocked && !paused) {
      startMusicLoop();
    } else {
      stopMusicLoop();
    }
  }

  function vibrate(ms) {
    if (!getSettings().vibration) return;
    const duration = Math.max(8, Math.min(40, ms || 14));
    try {
      if (root.NativeGameBridge && typeof root.NativeGameBridge.vibrate === 'function') {
        root.NativeGameBridge.vibrate(duration);
        return;
      }
      if (root.navigator && typeof root.navigator.vibrate === 'function') {
        root.navigator.vibrate(duration);
      }
    } catch (_err) {
      // Ignore
    }
  }

  CSM.Audio = {
    unlock,
    syncMusic,
    setPaused(isPaused) {
      paused = !!isPaused;
      if (paused) {
        stopMusicLoop();
        if (ctx && ctx.state === 'running') {
          ctx.suspend().catch(() => {});
        }
      } else if (unlocked) {
        if (ctx && ctx.state === 'suspended') {
          ctx.resume().catch(() => {});
        }
        syncMusic();
      }
    },
    vibrate,
    playTap() {
      playTone(540, 0.055, 'sine', 0.08, 0, 380);
    },
    playPick() {
      playTone(440, 0.085, 'sine', 0.12, 0, 680);
      vibrate(12);
    },
    playDrop() {
      playTone(520, 0.095, 'triangle', 0.14, 0, 260);
      playTone(760, 0.05, 'sine', 0.05, 0.015, 580);
      vibrate(18);
    },
    playPour(duration) {
      playPourNoise(duration || 0.36);
      vibrate(16);
    },
    playInvalid() {
      playTone(175, 0.11, 'sawtooth', 0.06, 0, 145);
      playTone(150, 0.13, 'sawtooth', 0.055, 0.1, 120);
      vibrate(22);
    },
    playReveal() {
      playTone(620, 0.09, 'sine', 0.1, 0, 980);
      playTone(980, 0.12, 'triangle', 0.08, 0.06, 1280);
    },
    playTubeComplete() {
      playTone(523.25, 0.18, 'triangle', 0.12, 0.0);
      playTone(659.25, 0.18, 'triangle', 0.12, 0.07);
      playTone(783.99, 0.24, 'triangle', 0.13, 0.14);
      playTone(1046.5, 0.34, 'sine', 0.11, 0.22);
      vibrate(24);
    },
    playCombo(mult) {
      const shift = Math.min(4, Math.max(0, mult - 2)) * 90;
      playTone(660 + shift, 0.12, 'sine', 0.11, 0, 880 + shift);
      playTone(880 + shift, 0.18, 'triangle', 0.1, 0.08, 1175 + shift);
    },
    playLevelWin() {
      const notes = [523.25, 659.25, 783.99, 1046.5, 1318.5];
      notes.forEach((f, i) => {
        playTone(f, i === notes.length - 1 ? 0.55 : 0.22, i < 3 ? 'triangle' : 'sine', 0.13, i * 0.085);
      });
      vibrate(30);
    },
    playCoin() {
      playTone(987.77, 0.1, 'sine', 0.11, 0);
      playTone(1318.5, 0.26, 'sine', 0.12, 0.075);
    },
    playStar(index) {
      const freqs = [659.25, 880, 1174.66];
      const f = freqs[Math.min(2, index || 0)];
      playTone(f, 0.22, 'triangle', 0.12, 0);
      playTone(f * 1.5, 0.25, 'sine', 0.06, 0.04);
    },
    playTick() {
      playTone(920, 0.045, 'square', 0.03, 0, 740);
    },
  };
})(window);
