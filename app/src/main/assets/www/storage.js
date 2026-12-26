(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});
  const CONFIG = CSM.CONFIG;

  function createDefaultSave() {
    const currentLevel = {};
    const stars = {};
    const selectedSkin = {};
    const unlockedSkins = {};

    CONFIG.MODES.forEach((mode) => {
      currentLevel[mode.id] = 1;
      stars[mode.id] = {};
      selectedSkin[mode.id] = mode.skins[0].id;
      unlockedSkins[mode.skins[0].id] = true;
    });

    return {
      coins: 120,
      lastMode: CONFIG.MODES[0].id,
      currentLevel,
      stars,
      unlockedSkins,
      selectedSkin,
      settings: {
        sound: true,
        music: false,
        vibration: true,
        colorBlind: false,
      },
      lastDailyRewardDate: '',
      winsSinceInterstitial: 0,
      lastInterstitialAt: 0,
    };
  }

  function sanitizeSave(raw) {
    const def = createDefaultSave();
    if (!raw || typeof raw !== 'object') return def;

    const out = createDefaultSave();
    out.coins = Number.isFinite(raw.coins) && raw.coins >= 0 ? Math.floor(raw.coins) : def.coins;

    if (typeof raw.lastMode === 'string' && CONFIG.MODES.some((m) => m.id === raw.lastMode)) {
      out.lastMode = raw.lastMode;
    }

    if (raw.unlockedSkins && typeof raw.unlockedSkins === 'object') {
      Object.keys(raw.unlockedSkins).forEach((k) => {
        if (raw.unlockedSkins[k] === true) out.unlockedSkins[k] = true;
      });
    }

    CONFIG.MODES.forEach((mode) => {
      out.unlockedSkins[mode.skins[0].id] = true;

      const lv = raw.currentLevel && raw.currentLevel[mode.id];
      if (Number.isFinite(lv) && lv >= 1) {
        out.currentLevel[mode.id] = Math.min(CONFIG.MAX_LEVEL, Math.floor(lv));
      }

      const modeStars = raw.stars && raw.stars[mode.id];
      if (modeStars && typeof modeStars === 'object') {
        Object.keys(modeStars).forEach((levelKey) => {
          const v = Number(modeStars[levelKey]);
          if (Number.isFinite(v) && v >= 1 && v <= 3) {
            out.stars[mode.id][levelKey] = Math.floor(v);
          }
        });
      }

      const skinId = raw.selectedSkin && raw.selectedSkin[mode.id];
      if (typeof skinId === 'string' && mode.skins.some((s) => s.id === skinId) && out.unlockedSkins[skinId]) {
        out.selectedSkin[mode.id] = skinId;
      }
    });

    if (raw.settings && typeof raw.settings === 'object') {
      out.settings.sound = typeof raw.settings.sound === 'boolean' ? raw.settings.sound : def.settings.sound;
      out.settings.music = typeof raw.settings.music === 'boolean' ? raw.settings.music : def.settings.music;
      out.settings.vibration = typeof raw.settings.vibration === 'boolean' ? raw.settings.vibration : def.settings.vibration;
      out.settings.colorBlind = typeof raw.settings.colorBlind === 'boolean' ? raw.settings.colorBlind : def.settings.colorBlind;
    }

    if (typeof raw.lastDailyRewardDate === 'string') {
      out.lastDailyRewardDate = raw.lastDailyRewardDate;
    }
    if (Number.isFinite(raw.winsSinceInterstitial) && raw.winsSinceInterstitial >= 0) {
      out.winsSinceInterstitial = Math.floor(raw.winsSinceInterstitial);
    }
    if (Number.isFinite(raw.lastInterstitialAt) && raw.lastInterstitialAt >= 0) {
      out.lastInterstitialAt = raw.lastInterstitialAt;
    }

    return out;
  }

  let state = createDefaultSave();

  function load() {
    try {
      const str = root.localStorage ? root.localStorage.getItem(CONFIG.SAVE_KEY) : null;
      if (str) {
        const parsed = JSON.parse(str);
        state = sanitizeSave(parsed);
      } else {
        state = createDefaultSave();
      }
    } catch (_err) {
      state = createDefaultSave();
    }
    return state;
  }

  function save() {
    try {
      if (root.localStorage) {
        root.localStorage.setItem(CONFIG.SAVE_KEY, JSON.stringify(state));
      }
    } catch (_err) {
      // Ignore quota / privacy mode errors gracefully
    }
  }

  function reset() {
    state = createDefaultSave();
    save();
    return state;
  }

  function getTodayKey() {
    const d = new Date();
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }

  CSM.Storage = {
    load,
    save,
    reset,
    get: () => state,
    getTodayKey,
    isDailyRewardAvailable: () => state.lastDailyRewardDate !== getTodayKey(),
    claimDailyReward(multiplier) {
      const today = getTodayKey();
      if (state.lastDailyRewardDate === today) return 0;
      const mult = multiplier && multiplier > 1 ? multiplier : 1;
      const earned = CONFIG.COIN_PRICES.dailyReward * mult;
      state.coins += earned;
      state.lastDailyRewardDate = today;
      save();
      return earned;
    },
    addCoins(amount) {
      if (!Number.isFinite(amount) || amount <= 0) return state.coins;
      state.coins += Math.floor(amount);
      save();
      return state.coins;
    },
    spendCoins(amount) {
      const cost = Math.floor(amount);
      if (cost <= 0) return true;
      if (state.coins < cost) return false;
      state.coins -= cost;
      save();
      return true;
    },
    setStars(modeId, level, starsCount) {
      if (!state.stars[modeId]) state.stars[modeId] = {};
      const key = String(level);
      const prev = state.stars[modeId][key] || 0;
      if (starsCount > prev) state.stars[modeId][key] = starsCount;
      if (level >= (state.currentLevel[modeId] || 1) && level < CONFIG.MAX_LEVEL) {
        state.currentLevel[modeId] = level + 1;
      }
      save();
    },
    getStars(modeId, level) {
      return (state.stars[modeId] && state.stars[modeId][String(level)]) || 0;
    },
    getTotalStars(modeId) {
      const map = state.stars[modeId] || {};
      let total = 0;
      Object.keys(map).forEach((k) => {
        total += map[k] || 0;
      });
      return total;
    },
    unlockSkin(skinId) {
      state.unlockedSkins[skinId] = true;
      save();
    },
    isSkinUnlocked(skinId) {
      return state.unlockedSkins[skinId] === true;
    },
    selectSkin(modeId, skinId) {
      if (!state.unlockedSkins[skinId]) return false;
      state.selectedSkin[modeId] = skinId;
      save();
      return true;
    },
    getSelectedSkin(modeId) {
      const mode = CONFIG.getMode(modeId);
      const id = state.selectedSkin[modeId];
      if (id && state.unlockedSkins[id] && mode.skins.some((s) => s.id === id)) {
        return id;
      }
      return mode.skins[0].id;
    },
  };
})(window);
