(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});

  /**
   * Single source of truth for all game configuration.
   * Edit values here to rebrand, rebalance difficulty, tweak prices, or change ad defaults.
   */
  const CONFIG = {
    GAME_NAME: 'Color Sort Mania',
    APP_VERSION: '1.0.0',
    PRIVACY_URL: 'https://example.github.io/privacy.html',
    SAVE_KEY: 'csm_save_v1',
    TUBE_CAPACITY: 4,
    MAX_LEVEL: 1000,
    FREE_UNDOS_PER_LEVEL: 5,
    MAX_EXTRA_TUBES_PER_LEVEL: 1,

    // AdMob / GameBridge defaults (overridden by window.GameBridge.config when native wrapper injects it)
    AD_DEFAULTS: {
      adsEnabled: true,
      interstitialEvery: 3,
      interstitialMinGapSec: 90,
      firstInterstitialLevel: 3,
    },

    // Coin economy & prices
    COIN_PRICES: {
      winBase: 10,
      winPerStar: 5,
      dailyReward: 50,
      dailyAdMultiplier: 3,
      winAdMultiplier: 2,
      skinUnlock: 300,
      undoPack: 50,      // +5 undos
      undoPackAmount: 5,
      extraTube: 100,    // +1 empty tube
      hint: 40,
      skipLevel: 150,
      revealAll: 80,     // Mystery mode only
      timeRushBonus: 60, // +15 seconds fallback when ads disabled
    },

    // Time Rush tuning
    TIME_RUSH: {
      baseSeconds: 60,
      extraSecondsPerColorAbove3: 8,
      maxStartSeconds: 135,
      tubeCompleteBonusSec: 3,
      comboWindowSec: 6,
      adBonusSec: 15,
      star3TimeRatio: 0.45,
      star2TimeRatio: 0.20,
    },

    // 12 high-contrast item colors + unique color-blind symbols + gem facet style
    ITEM_COLORS: [
      { id: 0,  name: 'Red',    hex: '#FF3B5C', light: '#FF8599', dark: '#B51737', symbol: 'circle',   gem: 'diamond',  ring: false },
      { id: 1,  name: 'Orange', hex: '#FF8A00', light: '#FFC066', dark: '#B55300', symbol: 'triangle', gem: 'kite',     ring: false },
      { id: 2,  name: 'Yellow', hex: '#FFD60A', light: '#FFF08A', dark: '#B58900', symbol: 'square',   gem: 'octa',     ring: true  },
      { id: 3,  name: 'Lime',   hex: '#9BE564', light: '#D2F8AC', dark: '#4F8F20', symbol: 'diamond',  gem: 'shield',   ring: false },
      { id: 4,  name: 'Green',  hex: '#22C55E', light: '#7AF0A4', dark: '#117A38', symbol: 'star',     gem: 'emerald',  ring: false },
      { id: 5,  name: 'Teal',   hex: '#14B8A6', light: '#74E9DC', dark: '#0B6E63', symbol: 'cross',    gem: 'hex',      ring: true  },
      { id: 6,  name: 'Cyan',   hex: '#22D3EE', light: '#99F0FC', dark: '#0E7D91', symbol: 'ring',     gem: 'marquise', ring: true  },
      { id: 7,  name: 'Blue',   hex: '#3B82F6', light: '#93C0FF', dark: '#1C4DA8', symbol: 'heart',    gem: 'penta',    ring: false },
      { id: 8,  name: 'Indigo', hex: '#6366F1', light: '#ADAFF9', dark: '#35349E', symbol: 'plusX',    gem: 'trapez',   ring: false },
      { id: 9,  name: 'Purple', hex: '#A855F7', light: '#D6A8FF', dark: '#6620AA', symbol: 'bar',      gem: 'crown',    ring: true  },
      { id: 10, name: 'Pink',   hex: '#F472B6', light: '#FBB8DC', dark: '#A62D6C', symbol: 'crescent', gem: 'heartGem', ring: false },
      { id: 11, name: 'Brown',  hex: '#A0522D', light: '#D28B67', dark: '#5C2C14', symbol: 'hex',      gem: 'cushion',  ring: false },
    ],

    // Difficulty curve: level range -> colors + empty tubes
    DIFFICULTY_TABLE: [
      { minLevel: 1,   maxLevel: 1,    colors: 3,  empty: 2 },
      { minLevel: 2,   maxLevel: 3,    colors: 4,  empty: 2 },
      { minLevel: 4,   maxLevel: 6,    colors: 5,  empty: 2 },
      { minLevel: 7,   maxLevel: 12,   colors: 6,  empty: 2 },
      { minLevel: 13,  maxLevel: 22,   colors: 7,  empty: 2 },
      { minLevel: 23,  maxLevel: 38,   colors: 8,  empty: 2 },
      { minLevel: 39,  maxLevel: 60,   colors: 9,  empty: 2 },
      { minLevel: 61,  maxLevel: 95,   colors: 10, empty: 2 },
      { minLevel: 96,  maxLevel: 150,  colors: 11, empty: 2 },
      { minLevel: 151, maxLevel: 1000, colors: 12, empty: 2 },
    ],

    // 4 game modes x 2 skins each
    MODES: [
      {
        index: 0,
        id: 'classic',
        name: 'Classic Ball Sort',
        shortName: 'Classic',
        tagline: 'Glossy balls in glass tubes',
        accent: '#3B82F6',
        accentGlow: 'rgba(59, 130, 246, 0.45)',
        pourMode: false,
        mystery: false,
        timed: false,
        skins: [
          {
            id: 'classic_marbles',
            name: 'Glossy Marbles',
            desc: 'Clear glass tubes & shiny 3D marbles',
            free: true,
            lightTheme: false,
            accent: '#38BDF8',
            bgTop: '#0A193A',
            bgBottom: '#102C60',
          },
          {
            id: 'classic_candy',
            name: 'Candy Pop',
            desc: 'Candy jars & pastel swirl spheres',
            free: false,
            lightTheme: true,
            accent: '#EC4899',
            bgTop: '#FFE4F0',
            bgBottom: '#D6F9F0',
          },
        ],
      },
      {
        index: 1,
        id: 'water',
        name: 'Water Sort',
        shortName: 'Water Sort',
        tagline: 'Smooth liquid pouring',
        accent: '#14B8A6',
        accentGlow: 'rgba(20, 184, 166, 0.45)',
        pourMode: true,
        mystery: false,
        timed: false,
        skins: [
          {
            id: 'water_neon',
            name: 'Neon Lab',
            desc: 'Glowing neon liquids & rising bubbles',
            free: true,
            lightTheme: false,
            accent: '#22D3EE',
            bgTop: '#06151C',
            bgBottom: '#0B2430',
          },
          {
            id: 'water_juice',
            name: 'Fresh Juice',
            desc: 'Juice glasses with wavy fruity layers',
            free: false,
            lightTheme: true,
            accent: '#FF8A00',
            bgTop: '#FFF8E1',
            bgBottom: '#DDFBE7',
          },
        ],
      },
      {
        index: 2,
        id: 'mystery',
        name: 'Mystery Sort',
        shortName: 'Mystery',
        tagline: 'Reveal hidden "?" colors',
        accent: '#A855F7',
        accentGlow: 'rgba(168, 85, 247, 0.45)',
        pourMode: false,
        mystery: true,
        timed: false,
        skins: [
          {
            id: 'mystery_gems',
            name: 'Royal Gems',
            desc: 'Cut gemstones & purple velvet stage',
            free: true,
            lightTheme: false,
            accent: '#C084FC',
            bgTop: '#1E0D36',
            bgBottom: '#351659',
          },
          {
            id: 'mystery_galaxy',
            name: 'Galaxy Orbs',
            desc: 'Ringed planet orbs & animated stars',
            free: false,
            lightTheme: false,
            accent: '#818CF8',
            bgTop: '#06081F',
            bgBottom: '#161142',
          },
        ],
      },
      {
        index: 3,
        id: 'timerush',
        name: 'Time Rush',
        shortName: 'Time Rush',
        tagline: 'Beat the clock with combos',
        accent: '#FF8A00',
        accentGlow: 'rgba(255, 138, 0, 0.45)',
        pourMode: false,
        mystery: false,
        timed: true,
        skins: [
          {
            id: 'rush_arcade',
            name: 'Arcade Neon',
            desc: 'Synthwave grid & glowing neon tubes',
            free: true,
            lightTheme: false,
            accent: '#F472B6',
            bgTop: '#160B2E',
            bgBottom: '#3B1152',
          },
          {
            id: 'rush_gold',
            name: 'Gold Rush',
            desc: 'Gold-rimmed tubes & coin-style balls',
            free: false,
            lightTheme: false,
            accent: '#FFD60A',
            bgTop: '#1A1307',
            bgBottom: '#38250A',
          },
        ],
      },
    ],
  };

  CONFIG.getDifficulty = function (level) {
    const lv = Math.max(1, Math.min(CONFIG.MAX_LEVEL, Math.floor(level)));
    for (let i = 0; i < CONFIG.DIFFICULTY_TABLE.length; i++) {
      const row = CONFIG.DIFFICULTY_TABLE[i];
      if (lv >= row.minLevel && lv <= row.maxLevel) {
        return { colors: row.colors, empty: row.empty, capacity: CONFIG.TUBE_CAPACITY };
      }
    }
    return { colors: 12, empty: 2, capacity: CONFIG.TUBE_CAPACITY };
  };

  CONFIG.getTimeRushSeconds = function (colorCount) {
    const extra = Math.max(0, colorCount - 3);
    return Math.min(
      CONFIG.TIME_RUSH.maxStartSeconds,
      CONFIG.TIME_RUSH.baseSeconds + extra * CONFIG.TIME_RUSH.extraSecondsPerColorAbove3
    );
  };

  CONFIG.getMode = function (modeId) {
    return CONFIG.MODES.find((m) => m.id === modeId) || CONFIG.MODES[0];
  };

  CONFIG.getSkin = function (modeId, skinId) {
    const mode = CONFIG.getMode(modeId);
    return mode.skins.find((s) => s.id === skinId) || mode.skins[0];
  };

  CSM.CONFIG = CONFIG;
})(window);
