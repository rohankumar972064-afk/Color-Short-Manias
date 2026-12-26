(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});
  const CONFIG = CSM.CONFIG;
  const Icons = CSM.Icons;
  const Storage = CSM.Storage;
  const Audio = CSM.Audio;
  const Bridge = CSM.Bridge;
  const Renderer = CSM.Renderer;

  let currentScreen = 'splash';
  let screenHistory = [];
  let activeModeId = 'classic';
  let mapShownLimit = 60;
  let gameCtrl = null;
  let previewRafId = null;
  let previewTime = 0;
  let previewLastTs = 0;
  let previewEntries = []; // { canvas, modeId, skinId }
  let modalOpen = false;
  let modalOnDismiss = null;
  let appPaused = false;

  // Splash animation
  let splashRafId = null;
  let splashStart = 0;

  // Confetti
  let confettiRafId = null;
  let confettiParts = [];

  function $(id) {
    return document.getElementById(id);
  }

  function iconHtml(name, cls) {
    return `<span class="ico ${cls || ''}">${Icons[name] || ''}</span>`;
  }

  function toast(msg) {
    const container = $('toast-container');
    if (!container) return;
    const el = document.createElement('div');
    el.className = 'toast';
    el.textContent = msg;
    container.appendChild(el);
    root.setTimeout(() => {
      el.style.transition = 'opacity 220ms ease, transform 220ms ease';
      el.style.opacity = '0';
      el.style.transform = 'translateY(8px)';
      root.setTimeout(() => el.remove(), 240);
    }, 2100);
  }

  function updateCoinsUI() {
    const coins = Storage.get().coins;
    document.querySelectorAll('.coin-val').forEach((el) => {
      el.textContent = String(coins);
    });
  }

  function updateDailyDot() {
    const dot = $('daily-dot');
    if (dot) {
      dot.style.display = Storage.isDailyRewardAvailable() ? 'block' : 'none';
    }
  }

  function hydrateStaticIcons() {
    document.querySelectorAll('.coin-ico').forEach((el) => {
      el.innerHTML = iconHtml('coin', 'ico-sm');
    });
    $('btn-home-settings').innerHTML = iconHtml('gear');
    $('btn-home-daily').querySelector('.ico-slot').innerHTML = iconHtml('gift');
    $('btn-home-play').querySelector('.play-ico').innerHTML = iconHtml('play', 'ico-sm');
    $('btn-map-back').innerHTML = iconHtml('back');
    $('btn-map-skins').innerHTML = `${iconHtml('palette', 'ico-sm')}<span>Skins</span>`;
    $('map-stars-pill').querySelector('.star-ico').innerHTML = iconHtml('star', 'ico-sm');
    $('btn-skins-back').innerHTML = iconHtml('back');
    $('btn-game-back').innerHTML = iconHtml('back');
    $('btn-settings-back').innerHTML = iconHtml('back');
    $('timer-ico').innerHTML = Icons.timer;
    $('btn-act-undo').querySelector('.ico-slot').innerHTML = iconHtml('undo');
    $('btn-act-restart').querySelector('.ico-slot').innerHTML = iconHtml('restart');
    $('btn-act-hint').querySelector('.ico-slot').innerHTML = iconHtml('bulb');
    $('btn-act-tube').querySelector('.ico-slot').innerHTML = iconHtml('tubePlus');
    $('settings-version').textContent = `${CONFIG.GAME_NAME} • Version ${CONFIG.APP_VERSION}`;
  }

  // Modal helpers
  function openModal(html, onDismiss) {
    modalOpen = true;
    modalOnDismiss = onDismiss || null;
    const backdrop = $('modal-backdrop');
    const card = $('modal-card');
    card.innerHTML = html;
    backdrop.classList.add('open');
  }

  function closeModal() {
    if (!modalOpen) return;
    modalOpen = false;
    $('modal-backdrop').classList.remove('open');
    stopConfetti();
    const cb = modalOnDismiss;
    modalOnDismiss = null;
    if (cb) cb();
  }

  // Screen navigation
  function showScreen(name, options) {
    const opts = options || {};
    if (!opts.skipHistory && currentScreen !== name && currentScreen !== 'splash') {
      screenHistory.push(currentScreen);
    }

    document.querySelectorAll('.screen').forEach((s) => s.classList.remove('active'));
    const nextEl = $(`screen-${name}`);
    if (nextEl) nextEl.classList.add('active');
    currentScreen = name;

    $('ambient-bg').style.display = name === 'game' ? 'none' : 'block';

    if (name === 'game') {
      stopPreviews();
      if (gameCtrl) {
        gameCtrl.resize();
        gameCtrl.start();
        gameCtrl.setPaused(appPaused);
      }
    } else {
      if (gameCtrl) gameCtrl.stop();
    }

    if (name === 'home') {
      screenHistory = [];
      renderHome();
      Bridge.showBannerOnce();
      startPreviews();
    } else if (name === 'map') {
      stopPreviews();
      renderLevelMap();
    } else if (name === 'skins') {
      renderSkinPicker();
      startPreviews();
    } else if (name === 'settings') {
      stopPreviews();
      renderSettings();
    }

    updateCoinsUI();
    updateDailyDot();
  }

  function goBack() {
    Audio.unlock();
    Audio.playTap();
    if (modalOpen) {
      // On Win modal, avoid accidental silent dismiss without returning cleanly
      closeModal();
      return;
    }
    if (currentScreen === 'home' || currentScreen === 'splash') {
      showExitDialog();
      return;
    }
    if (currentScreen === 'game') {
      showScreen('map', { skipHistory: true });
      return;
    }
    if (currentScreen === 'skins') {
      showScreen('map', { skipHistory: true });
      return;
    }
    const prev = screenHistory.pop() || 'home';
    showScreen(prev, { skipHistory: true });
  }

  // Live animated previews loop (Home mode cards + Skin Picker cards)
  function startPreviews() {
    if (previewRafId) return;
    previewLastTs = 0;
    const tick = (ts) => {
      if (previewEntries.length === 0 || (currentScreen !== 'home' && currentScreen !== 'skins')) {
        previewRafId = null;
        return;
      }
      if (!previewLastTs) previewLastTs = ts;
      const dt = Math.min(0.05, (ts - previewLastTs) / 1000);
      previewLastTs = ts;
      if (!appPaused) {
        previewTime += dt;
        for (let i = 0; i < previewEntries.length; i++) {
          const e = previewEntries[i];
          Renderer.renderPreview(e.canvas, e.modeId, e.skinId, previewTime + i * 0.45);
        }
      }
      previewRafId = root.requestAnimationFrame(tick);
    };
    previewRafId = root.requestAnimationFrame(tick);
  }

  function stopPreviews() {
    if (previewRafId) {
      root.cancelAnimationFrame(previewRafId);
      previewRafId = null;
    }
    previewEntries = [];
  }

  // 1. SPLASH SCREEN ANIMATION (balls dropping into glossy tube)
  function startSplashAnimation() {
    const canvas = $('splash-canvas');
    const dpr = Math.min(2, root.devicePixelRatio || 1);
    const size = 190;
    canvas.width = size * dpr;
    canvas.height = size * dpr;
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const dropColors = [0, 2, 6, 4]; // red, yellow, cyan, green
    splashStart = performance.now();

    function frame(now) {
      if (currentScreen !== 'splash') return;
      const elapsed = (now - splashStart) / 1000;
      ctx.clearRect(0, 0, size, size);

      const tw = 58;
      const th = 148;
      const tx = (size - tw) / 2;
      const ty = 26;
      const r = 22;

      Renderer.drawContainer(ctx, tx, ty, tw, th, 'classic_marbles', { drawBackOnly: true, time: elapsed });

      for (let i = 0; i < dropColors.length; i++) {
        const startT = 0.08 + i * 0.16;
        const local = Math.max(0, Math.min(1, (elapsed - startT) / 0.34));
        if (local <= 0) continue;
        // Bounce ease
        const eased =
          local < 0.72
            ? Math.pow(local / 0.72, 2)
            : 1 - Math.sin(((local - 0.72) / 0.28) * Math.PI) * 0.08;
        const pos = Renderer.getItemSlotPos({ x: tx, y: ty, w: tw, h: th, itemR: r }, i, 4);
        const startY = -28;
        const y = startY + (pos.y - startY) * eased;
        Renderer.drawItem(ctx, pos.x, y, r, dropColors[i], 'classic_marbles', { time: elapsed });
      }

      Renderer.drawContainer(ctx, tx, ty, tw, th, 'classic_marbles', {
        completed: elapsed > 0.92,
        capProgress: Math.max(0, Math.min(1, (elapsed - 0.92) / 0.2)),
        time: elapsed,
      });

      splashRafId = root.requestAnimationFrame(frame);
    }

    splashRafId = root.requestAnimationFrame(frame);

    root.setTimeout(() => {
      if (splashRafId) {
        root.cancelAnimationFrame(splashRafId);
        splashRafId = null;
      }
      showScreen('home');
    }, 1250);
  }

  // 2. HOME SCREEN
  function renderHome() {
    const save = Storage.get();
    const lastMode = CONFIG.getMode(save.lastMode);
    const lastLv = save.currentLevel[lastMode.id] || 1;
    $('home-play-meta').textContent = `${lastMode.name} • Level ${lastLv}`;

    const grid = $('home-mode-grid');
    grid.innerHTML = '';
    previewEntries = [];

    CONFIG.MODES.forEach((mode) => {
      const curLv = save.currentLevel[mode.id] || 1;
      const skinId = Storage.getSelectedSkin(mode.id);
      const totalStars = Storage.getTotalStars(mode.id);
      const progressPct = Math.min(100, Math.round(((curLv - 1) / 50) * 100)); // milestone bar per 50 levels

      const card = document.createElement('button');
      card.className = 'mode-card';
      card.setAttribute('aria-label', `${mode.name}, Level ${curLv}`);
      card.innerHTML = `
        <div class="mode-card-preview"><canvas></canvas></div>
        <div class="mode-card-name">${mode.name}</div>
        <div class="mode-card-meta">
          <span>Level ${curLv}</span>
          <span class="mode-card-stars">${iconHtml('star', 'ico-sm')}${totalStars}</span>
        </div>
        <div class="progress-track">
          <div class="progress-fill" style="width:${Math.max(4, progressPct)}%"></div>
        </div>
      `;
      const canvas = card.querySelector('canvas');
      previewEntries.push({ canvas, modeId: mode.id, skinId });

      card.addEventListener('click', () => {
        Audio.unlock();
        Audio.playTap();
        activeModeId = mode.id;
        save.lastMode = mode.id;
        Storage.save();
        mapShownLimit = Math.max(60, Math.ceil((curLv + 15) / 50) * 50);
        showScreen('map');
      });

      grid.appendChild(card);
    });
  }

  // 3. LEVEL MAP SCREEN
  function renderLevelMap() {
    const mode = CONFIG.getMode(activeModeId);
    const save = Storage.get();
    const curLv = save.currentLevel[mode.id] || 1;

    $('map-title').textContent = mode.name;
    $('map-subtitle').textContent = `Current: Level ${curLv}`;
    $('map-total-stars').textContent = String(Storage.getTotalStars(mode.id));

    const grid = $('level-grid');
    grid.innerHTML = '';

    const limit = Math.min(CONFIG.MAX_LEVEL, mapShownLimit);
    for (let lv = 1; lv <= limit; lv++) {
      const stars = Storage.getStars(mode.id, lv);
      const isCurrent = lv === curLv;
      const isUnlocked = lv <= curLv;

      const btn = document.createElement('button');
      btn.className = 'level-bubble';
      if (isCurrent) btn.classList.add('current');
      else if (stars > 0) btn.classList.add('completed');
      else if (!isUnlocked) btn.classList.add('locked');

      let starsHtml = '';
      if (stars > 0) {
        starsHtml = '<div class="level-stars">';
        for (let s = 1; s <= 3; s++) {
          starsHtml += `<span class="${s <= stars ? '' : 'empty'}" style="width:12px;height:12px;display:inline-flex">${Icons.star}</span>`;
        }
        starsHtml += '</div>';
      } else if (!isUnlocked) {
        starsHtml = `<span style="width:14px;height:14px;display:inline-flex;opacity:0.65">${Icons.lock}</span>`;
      }

      btn.innerHTML = `<span>${lv}</span>${starsHtml}`;
      btn.setAttribute('aria-label', `Level ${lv}${isUnlocked ? '' : ' locked'}`);
      btn.addEventListener('click', () => {
        Audio.unlock();
        if (!isUnlocked) {
          Audio.playInvalid();
          toast(`Complete Level ${curLv} first`);
          return;
        }
        Audio.playTap();
        startLevel(mode.id, lv);
      });
      grid.appendChild(btn);
    }

    const moreBtn = $('btn-map-more');
    moreBtn.style.display = limit < CONFIG.MAX_LEVEL ? 'inline-flex' : 'none';

    // Scroll current level into view gently
    root.requestAnimationFrame(() => {
      const curEl = grid.querySelector('.level-bubble.current');
      if (curEl && curEl.scrollIntoView) {
        curEl.scrollIntoView({ block: 'center', behavior: 'auto' });
      }
    });
  }

  // 4. SKIN PICKER SCREEN
  function renderSkinPicker() {
    const mode = CONFIG.getMode(activeModeId);
    const selectedId = Storage.getSelectedSkin(mode.id);
    const adsOn = Bridge.isAdsEnabled();

    $('skins-title').textContent = `${mode.shortName} Skins`;
    $('skins-subtitle').textContent = 'Live preview';

    const list = $('skin-list');
    list.innerHTML = '';
    previewEntries = [];

    mode.skins.forEach((skin) => {
      const unlocked = Storage.isSkinUnlocked(skin.id);
      const isSelected = skin.id === selectedId;

      const card = document.createElement('div');
      card.className = `skin-card${isSelected ? ' selected' : ''}`;

      let actionsHtml = '';
      if (isSelected) {
        actionsHtml = `<button class="btn-secondary" disabled>${iconHtml('check', 'ico-sm')}<span>Selected</span></button>`;
      } else if (unlocked) {
        actionsHtml = `<button class="btn-primary" data-action="select">Select Skin</button>`;
      } else {
        actionsHtml = `<button class="btn-primary" data-action="buy">${iconHtml('coin', 'ico-sm')}<span>Unlock ${CONFIG.COIN_PRICES.skinUnlock}</span></button>`;
        if (adsOn) {
          actionsHtml += `<button class="btn-ad" data-action="ad">${iconHtml('adTv', 'ico-sm')}<span>Unlock</span></button>`;
        }
      }

      card.innerHTML = `
        <div class="skin-preview-box"><canvas></canvas></div>
        <div class="skin-info">
          <div>
            <div class="skin-name">${skin.name}</div>
            <div class="skin-desc">${skin.desc}</div>
          </div>
          ${isSelected ? '<span class="skin-badge">Selected</span>' : unlocked ? '<span class="skin-badge">Owned</span>' : ''}
        </div>
        <div class="skin-actions">${actionsHtml}</div>
      `;

      const canvas = card.querySelector('canvas');
      previewEntries.push({ canvas, modeId: mode.id, skinId: skin.id });

      const selBtn = card.querySelector('[data-action="select"]');
      if (selBtn) {
        selBtn.addEventListener('click', () => {
          Audio.playTap();
          Storage.selectSkin(mode.id, skin.id);
          if (gameCtrl) gameCtrl.setSkin(skin.id);
          renderSkinPicker();
          startPreviews();
        });
      }

      const buyBtn = card.querySelector('[data-action="buy"]');
      if (buyBtn) {
        buyBtn.addEventListener('click', () => {
          if (!Storage.spendCoins(CONFIG.COIN_PRICES.skinUnlock)) {
            Audio.playInvalid();
            toast(`Need ${CONFIG.COIN_PRICES.skinUnlock} coins`);
            return;
          }
          Storage.unlockSkin(skin.id);
          Storage.selectSkin(mode.id, skin.id);
          Audio.playCoin();
          updateCoinsUI();
          toast(`${skin.name} unlocked!`);
          renderSkinPicker();
          startPreviews();
        });
      }

      const adBtn = card.querySelector('[data-action="ad"]');
      if (adBtn) {
        adBtn.addEventListener('click', () => {
          Audio.playTap();
          Bridge.requestRewarded().then((earned) => {
            if (!earned) return;
            Storage.unlockSkin(skin.id);
            Storage.selectSkin(mode.id, skin.id);
            Audio.playCoin();
            toast(`${skin.name} unlocked!`);
            renderSkinPicker();
            startPreviews();
          });
        });
      }

      list.appendChild(card);
    });
  }

  // 5. GAME SCREEN
  function ensureGameCtrl() {
    if (gameCtrl) return gameCtrl;
    const canvas = $('game-canvas');
    gameCtrl = CSM.createGame(canvas, {
      onHudUpdate(hud) {
        $('game-level-title').textContent = `Level ${hud.level}`;
        $('game-mode-subtitle').textContent = hud.mode.name;
        $('screen-game').classList.toggle('light-skin', !!hud.skin.lightTheme);

        // Undo badge
        const undoBadge = $('undo-badge');
        undoBadge.textContent = hud.undosLeft > 0 ? String(hud.undosLeft) : '+';
        undoBadge.classList.toggle('ad', hud.undosLeft <= 0 && Bridge.isAdsEnabled());

        // Extra tube disabled after use
        $('btn-act-tube').disabled = hud.extraTubeUsed;

        // Timer bar for Time Rush
        const timerWrap = $('timer-wrap');
        timerWrap.classList.toggle('visible', !!hud.mode.timed);
        if (hud.mode.timed) {
          updateTimerBar(hud.timeLeft, hud.timeTotal);
        }

        // Mystery reveal all button
        const mBar = $('mystery-bar');
        const showReveal = hud.mode.mystery && hud.hasUnrevealed && !hud.won;
        mBar.classList.toggle('visible', showReveal);
        if (showReveal) {
          const btn = $('btn-mystery-reveal');
          if (Bridge.isAdsEnabled()) {
            btn.innerHTML = `${iconHtml('adTv', 'ico-sm')}<span>Reveal All</span>`;
          } else {
            btn.innerHTML = `${iconHtml('eye', 'ico-sm')}<span>Reveal All (${CONFIG.COIN_PRICES.revealAll})</span>`;
          }
        }
      },
      onTimerTick(left, total) {
        updateTimerBar(left, total);
      },
      onWin(info) {
        handleWin(info);
      },
      onNoMoves() {
        showNoMovesDialog();
      },
      onTimeUp() {
        showTimeUpDialog();
      },
    });
    return gameCtrl;
  }

  function updateTimerBar(left, total) {
    const pct = total > 0 ? Math.max(0, Math.min(100, (left / total) * 100)) : 0;
    const fill = $('timer-fill');
    fill.style.width = `${pct}%`;
    fill.classList.toggle('low', left <= 12);
    $('timer-label').textContent = `${Math.ceil(left)}s`;
  }

  function startLevel(modeId, level) {
    activeModeId = modeId;
    Storage.get().lastMode = modeId;
    Storage.save();
    const ctrl = ensureGameCtrl();
    showScreen('game');
    ctrl.loadLevel(modeId, level);
  }

  // Action button modals (Coin OR Rewarded Ad fallback)
  function showUndoPackDialog() {
    const adsOn = Bridge.isAdsEnabled();
    const cost = CONFIG.COIN_PRICES.undoPack;
    const amt = CONFIG.COIN_PRICES.undoPackAmount;
    openModal(`
      <h2 class="modal-title">Out of Undos</h2>
      <p class="modal-body">Get +${amt} more undos to keep going.</p>
      <div class="modal-actions">
        ${adsOn ? `<button id="m-undo-ad" class="btn-ad">${iconHtml('adTv', 'ico-sm')}<span>+${amt} Undos</span></button>` : ''}
        <button id="m-undo-coin" class="btn-primary">${iconHtml('coin', 'ico-sm')}<span>${cost} Coins</span></button>
        <button id="m-undo-cancel" class="btn-secondary">Close</button>
      </div>
    `);
    const adBtn = $('m-undo-ad');
    if (adBtn) {
      adBtn.onclick = () => {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          gameCtrl.addUndos(amt);
          closeModal();
          toast(`+${amt} undos added!`);
        });
      };
    }
    $('m-undo-coin').onclick = () => {
      if (!Storage.spendCoins(cost)) {
        Audio.playInvalid();
        toast(`Need ${cost} coins`);
        return;
      }
      Audio.playCoin();
      updateCoinsUI();
      gameCtrl.addUndos(amt);
      closeModal();
      toast(`+${amt} undos added!`);
    };
    $('m-undo-cancel').onclick = () => closeModal();
  }

  function showExtraTubeDialog() {
    const adsOn = Bridge.isAdsEnabled();
    const cost = CONFIG.COIN_PRICES.extraTube;
    openModal(`
      <h2 class="modal-title">Extra Tube</h2>
      <p class="modal-body">Add one empty tube to this level (once per level).</p>
      <div class="modal-actions">
        ${adsOn ? `<button id="m-tube-ad" class="btn-ad">${iconHtml('adTv', 'ico-sm')}<span>Add +1 Tube</span></button>` : ''}
        <button id="m-tube-coin" class="btn-primary">${iconHtml('coin', 'ico-sm')}<span>${cost} Coins</span></button>
        <button id="m-tube-cancel" class="btn-secondary">Cancel</button>
      </div>
    `);
    const adBtn = $('m-tube-ad');
    if (adBtn) {
      adBtn.onclick = () => {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          closeModal();
          gameCtrl.addExtraTube();
        });
      };
    }
    $('m-tube-coin').onclick = () => {
      if (!Storage.spendCoins(cost)) {
        Audio.playInvalid();
        toast(`Need ${cost} coins`);
        return;
      }
      Audio.playCoin();
      updateCoinsUI();
      closeModal();
      gameCtrl.addExtraTube();
    };
    $('m-tube-cancel').onclick = () => closeModal();
  }

  function showHintOrSkipDialog() {
    const adsOn = Bridge.isAdsEnabled();
    const hintCost = CONFIG.COIN_PRICES.hint;
    const skipCost = CONFIG.COIN_PRICES.skipLevel;
    openModal(`
      <h2 class="modal-title">Need a Hand?</h2>
      <p class="modal-body">Highlight the next smart move or skip to the next level.</p>
      <div class="modal-actions">
        ${adsOn ? `<button id="m-hint-ad" class="btn-ad">${iconHtml('adTv', 'ico-sm')}<span>Free Hint</span></button>` : ''}
        <button id="m-hint-coin" class="btn-primary">${iconHtml('bulb', 'ico-sm')}<span>Hint (${hintCost})</span></button>
        ${adsOn ? `<button id="m-skip-ad" class="btn-secondary">${iconHtml('adTv', 'ico-sm')}<span>Skip Level</span></button>` : `<button id="m-skip-coin" class="btn-secondary">${iconHtml('skip', 'ico-sm')}<span>Skip (${skipCost})</span></button>`}
        <button id="m-hint-cancel" class="btn-secondary">Close</button>
      </div>
    `);
    const hAd = $('m-hint-ad');
    if (hAd) {
      hAd.onclick = () => {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          closeModal();
          gameCtrl.showHint();
        });
      };
    }
    $('m-hint-coin').onclick = () => {
      if (!Storage.spendCoins(hintCost)) {
        Audio.playInvalid();
        toast(`Need ${hintCost} coins`);
        return;
      }
      Audio.playCoin();
      updateCoinsUI();
      closeModal();
      gameCtrl.showHint();
    };
    const sAd = $('m-skip-ad');
    if (sAd) {
      sAd.onclick = () => {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          const st = gameCtrl.getState();
          Storage.setStars(st.modeId, st.level, 1);
          closeModal();
          const nextLv = Math.min(CONFIG.MAX_LEVEL, st.level + 1);
          startLevel(st.modeId, nextLv);
        });
      };
    }
    const sCoin = $('m-skip-coin');
    if (sCoin) {
      sCoin.onclick = () => {
        if (!Storage.spendCoins(skipCost)) {
          Audio.playInvalid();
          toast(`Need ${skipCost} coins`);
          return;
        }
        Audio.playCoin();
        updateCoinsUI();
        const st = gameCtrl.getState();
        Storage.setStars(st.modeId, st.level, 1);
        closeModal();
        startLevel(st.modeId, Math.min(CONFIG.MAX_LEVEL, st.level + 1));
      };
    }
    $('m-hint-cancel').onclick = () => closeModal();
  }

  function showNoMovesDialog() {
    const st = gameCtrl.getState();
    const adsOn = Bridge.isAdsEnabled();
    openModal(`
      <h2 class="modal-title">No Moves Left!</h2>
      <p class="modal-body">Try undoing a move, adding an extra tube, or restarting.</p>
      <div class="modal-actions">
        <button id="m-nm-undo" class="btn-secondary">${iconHtml('undo', 'ico-sm')}<span>Undo (${st.undosLeft})</span></button>
        ${!st.extraTubeUsed ? `<button id="m-nm-tube" class="${adsOn ? 'btn-ad' : 'btn-primary'}">${iconHtml(adsOn ? 'adTv' : 'tubePlus', 'ico-sm')}<span>+1 Extra Tube</span></button>` : ''}
        <button id="m-nm-restart" class="btn-primary">${iconHtml('restart', 'ico-sm')}<span>Restart</span></button>
      </div>
    `);
    $('m-nm-undo').onclick = () => {
      closeModal();
      const res = gameCtrl.undo();
      if (res === 'no_undos') showUndoPackDialog();
    };
    const tb = $('m-nm-tube');
    if (tb) {
      tb.onclick = () => {
        if (adsOn) {
          Bridge.requestRewarded().then((earned) => {
            if (!earned) return;
            closeModal();
            gameCtrl.addExtraTube();
          });
        } else {
          showExtraTubeDialog();
        }
      };
    }
    $('m-nm-restart').onclick = () => {
      closeModal();
      gameCtrl.restartLevel();
    };
  }

  function showTimeUpDialog() {
    const adsOn = Bridge.isAdsEnabled();
    const bonus = CONFIG.TIME_RUSH.adBonusSec;
    const cost = CONFIG.COIN_PRICES.timeRushBonus;
    openModal(`
      <h2 class="modal-title">Time's Up!</h2>
      <p class="modal-body">So close! Grab +${bonus} seconds or retry the level.</p>
      <div class="modal-actions">
        ${adsOn ? `<button id="m-tu-ad" class="btn-ad">${iconHtml('adTv', 'ico-sm')}<span>+${bonus} s</span></button>` : `<button id="m-tu-coin" class="btn-primary">${iconHtml('coin', 'ico-sm')}<span>+${bonus} s (${cost})</span></button>`}
        <button id="m-tu-retry" class="btn-secondary">${iconHtml('restart', 'ico-sm')}<span>Retry</span></button>
      </div>
    `);
    const adBtn = $('m-tu-ad');
    if (adBtn) {
      adBtn.onclick = () => {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          closeModal();
          gameCtrl.addTimeSeconds(bonus);
        });
      };
    }
    const cBtn = $('m-tu-coin');
    if (cBtn) {
      cBtn.onclick = () => {
        if (!Storage.spendCoins(cost)) {
          Audio.playInvalid();
          toast(`Need ${cost} coins`);
          return;
        }
        Audio.playCoin();
        updateCoinsUI();
        closeModal();
        gameCtrl.addTimeSeconds(bonus);
      };
    }
    $('m-tu-retry').onclick = () => {
      closeModal();
      gameCtrl.restartLevel();
    };
  }

  // 6. WIN SCREEN WITH CONFETTI
  function startConfetti() {
    const canvas = $('confetti-canvas');
    const dpr = Math.min(2, root.devicePixelRatio || 1);
    const w = root.innerWidth;
    const h = root.innerHeight;
    canvas.style.display = 'block';
    canvas.width = Math.floor(w * dpr);
    canvas.height = Math.floor(h * dpr);
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const palette = CONFIG.ITEM_COLORS.map((c) => c.hex);
    confettiParts = [];
    for (let i = 0; i < 90; i++) {
      confettiParts.push({
        x: Math.random() * w,
        y: -20 - Math.random() * h * 0.4,
        vx: (Math.random() - 0.5) * 140,
        vy: 140 + Math.random() * 210,
        size: 6 + Math.random() * 7,
        rot: Math.random() * Math.PI * 2,
        vrot: (Math.random() - 0.5) * 9,
        color: palette[i % palette.length],
      });
    }

    let last = 0;
    function step(ts) {
      if (!last) last = ts;
      const dt = Math.min(0.05, (ts - last) / 1000);
      last = ts;
      ctx.clearRect(0, 0, w, h);
      let alive = 0;
      for (let i = 0; i < confettiParts.length; i++) {
        const p = confettiParts[i];
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.vy += 120 * dt;
        p.rot += p.vrot * dt;
        if (p.y < h + 30) alive++;
        ctx.save();
        ctx.translate(p.x, p.y);
        ctx.rotate(p.rot);
        ctx.fillStyle = p.color;
        ctx.fillRect(-p.size / 2, -p.size * 0.3, p.size, p.size * 0.6);
        ctx.restore();
      }
      if (alive > 0 && modalOpen) {
        confettiRafId = root.requestAnimationFrame(step);
      } else {
        stopConfetti();
      }
    }
    confettiRafId = root.requestAnimationFrame(step);
  }

  function stopConfetti() {
    if (confettiRafId) {
      root.cancelAnimationFrame(confettiRafId);
      confettiRafId = null;
    }
    const canvas = $('confetti-canvas');
    if (canvas) canvas.style.display = 'none';
  }

  function handleWin(info) {
    const baseCoins = CONFIG.COIN_PRICES.winBase + info.stars * CONFIG.COIN_PRICES.winPerStar;
    Storage.setStars(info.modeId, info.level, info.stars);
    Storage.addCoins(baseCoins);
    updateCoinsUI();

    const adsOn = Bridge.isAdsEnabled();
    let doubled = false;

    openModal(`
      <h2 class="win-title">LEVEL COMPLETE!</h2>
      <div class="win-stars">
        <div class="win-star" id="ws-1">${Icons.star}</div>
        <div class="win-star mid" id="ws-2">${Icons.star}</div>
        <div class="win-star" id="ws-3">${Icons.star}</div>
      </div>
      <div class="win-reward-box">
        ${iconHtml('coin')}
        <span id="win-coin-num">+0</span>
      </div>
      <div class="modal-actions">
        <button id="m-win-next" class="btn-primary">NEXT LEVEL</button>
        ${adsOn ? `<button id="m-win-2x" class="btn-ad">${iconHtml('adTv', 'ico-sm')}<span>x2 Coins (+${baseCoins})</span></button>` : ''}
        <button id="m-win-replay" class="btn-secondary">${iconHtml('restart', 'ico-sm')}<span>Replay</span></button>
      </div>
    `);

    startConfetti();

    // Animate stars popping in sequentially
    for (let s = 1; s <= info.stars; s++) {
      root.setTimeout(() => {
        const el = $(`ws-${s}`);
        if (el) {
          el.classList.add('earned');
          Audio.playStar(s - 1);
        }
      }, 220 + s * 210);
    }

    // Count up coins
    let shown = 0;
    const coinTimer = root.setInterval(() => {
      shown = Math.min(baseCoins, shown + Math.max(1, Math.ceil(baseCoins / 18)));
      const el = $('win-coin-num');
      if (el) el.textContent = `+${shown}`;
      if (shown >= baseCoins) root.clearInterval(coinTimer);
    }, 35);

    const x2Btn = $('m-win-2x');
    if (x2Btn) {
      x2Btn.onclick = () => {
        if (doubled) return;
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          doubled = true;
          Storage.addCoins(baseCoins);
          Audio.playCoin();
          updateCoinsUI();
          const el = $('win-coin-num');
          if (el) el.textContent = `+${baseCoins * 2}`;
          x2Btn.disabled = true;
          x2Btn.innerHTML = `${iconHtml('check', 'ico-sm')}<span>Coins Doubled!</span>`;
        });
      };
    }

    $('m-win-replay').onclick = () => {
      root.clearInterval(coinTimer);
      closeModal();
      startLevel(info.modeId, info.level);
    };

    $('m-win-next').onclick = () => {
      root.clearInterval(coinTimer);
      const nextBtn = $('m-win-next');
      nextBtn.disabled = true;
      Bridge.maybeShowInterstitial(info.level).then(() => {
        closeModal();
        const nextLv = Math.min(CONFIG.MAX_LEVEL, info.level + 1);
        startLevel(info.modeId, nextLv);
      });
    };
  }

  // 7. SETTINGS SCREEN
  function renderSettings() {
    const s = Storage.get().settings;
    const list = $('settings-list');

    function rowToggle(id, iconName, title, sub, val) {
      return `
        <div class="setting-row">
          <div class="setting-left">
            ${iconHtml(iconName)}
            <div>
              <div class="setting-label">${title}</div>
              <div class="setting-sub">${sub}</div>
            </div>
          </div>
          <button id="${id}" class="toggle-btn${val ? ' on' : ''}" role="switch" aria-checked="${val}" aria-label="${title}">
            <span class="toggle-track"><span class="toggle-thumb"></span></span>
          </button>
        </div>
      `;
    }

    list.innerHTML = `
      ${rowToggle('tog-sound', 'soundOn', 'Sound Effects', 'Pops, pours & chimes', s.sound)}
      ${rowToggle('tog-music', 'music', 'Soft Music', 'Calm generated loop', s.music)}
      ${rowToggle('tog-vibe', 'vibrate', 'Vibration', 'Tactile haptic taps', s.vibration)}
      ${rowToggle('tog-cb', 'shapes', 'Color-Blind Mode', 'Draw unique symbol on each color', s.colorBlind)}
      <button id="btn-set-privacy" class="setting-row" style="width:100%;text-align:left">
        <div class="setting-left">
          ${iconHtml('shield')}
          <div>
            <div class="setting-label">Privacy Policy</div>
            <div class="setting-sub">View offline policy URL</div>
          </div>
        </div>
      </button>
      <button id="btn-set-reset" class="setting-row" style="width:100%;text-align:left;border-color:rgba(255,92,120,0.35)">
        <div class="setting-left" style="color:#ff8599">
          ${iconHtml('trash')}
          <div>
            <div class="setting-label">Reset Progress</div>
            <div class="setting-sub">Clear levels, stars & coins</div>
          </div>
        </div>
      </button>
    `;

    function bindToggle(id, key, onChange) {
      $(id).onclick = () => {
        Audio.unlock();
        const st = Storage.get().settings;
        st[key] = !st[key];
        Storage.save();
        Audio.playTap();
        if (onChange) onChange(st[key]);
        renderSettings();
      };
    }

    bindToggle('tog-sound', 'sound');
    bindToggle('tog-music', 'music', () => Audio.syncMusic());
    bindToggle('tog-vibe', 'vibration', (v) => {
      if (v) Audio.vibrate(20);
    });
    bindToggle('tog-cb', 'colorBlind');

    $('btn-set-privacy').onclick = () => {
      Audio.playTap();
      root.open(CONFIG.PRIVACY_URL, '_blank', 'noopener,noreferrer');
    };

    $('btn-set-reset').onclick = () => {
      Audio.playTap();
      openModal(`
        <h2 class="modal-title">Reset Progress?</h2>
        <p class="modal-body">This will erase all stars, levels, coins, and unlocked skins on this device.</p>
        <div class="modal-actions-row">
          <button id="m-rst-no" class="btn-secondary">Cancel</button>
          <button id="m-rst-yes" class="btn-danger">Reset</button>
        </div>
      `);
      $('m-rst-no').onclick = () => closeModal();
      $('m-rst-yes').onclick = () => {
        Storage.reset();
        updateCoinsUI();
        updateDailyDot();
        closeModal();
        toast('Progress reset');
        renderSettings();
      };
    };
  }

  // 8. DAILY REWARD DIALOG
  function showDailyRewardDialog() {
    const avail = Storage.isDailyRewardAvailable();
    const base = CONFIG.COIN_PRICES.dailyReward;
    const mult = CONFIG.COIN_PRICES.dailyAdMultiplier;
    const adsOn = Bridge.isAdsEnabled();

    if (!avail) {
      openModal(`
        <h2 class="modal-title">Daily Reward</h2>
        <p class="modal-body">Already claimed today! Come back tomorrow for +${base} free coins.</p>
        <div class="modal-actions">
          <button id="m-dr-ok" class="btn-primary">Awesome</button>
        </div>
      `);
      $('m-dr-ok').onclick = () => closeModal();
      return;
    }

    openModal(`
      <h2 class="modal-title">Daily Reward!</h2>
      <p class="modal-body">Welcome back! Claim your daily bonus coins.</p>
      <div class="win-reward-box">
        ${iconHtml('coin')}
        <span>+${base}</span>
      </div>
      <div class="modal-actions">
        ${adsOn ? `<button id="m-dr-x3" class="btn-ad">${iconHtml('adTv', 'ico-sm')}<span>Claim x${mult} (+${base * mult})</span></button>` : ''}
        <button id="m-dr-claim" class="btn-primary">Claim +${base}</button>
      </div>
    `);

    const x3Btn = $('m-dr-x3');
    if (x3Btn) {
      x3Btn.onclick = () => {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          const gain = Storage.claimDailyReward(mult);
          Audio.playCoin();
          updateCoinsUI();
          updateDailyDot();
          closeModal();
          toast(`+${gain} coins claimed!`);
        });
      };
    }

    $('m-dr-claim').onclick = () => {
      const gain = Storage.claimDailyReward(1);
      Audio.playCoin();
      updateCoinsUI();
      updateDailyDot();
      closeModal();
      toast(`+${gain} coins claimed!`);
    };
  }

  function showExitDialog() {
    openModal(`
      <h2 class="modal-title">Exit Game?</h2>
      <p class="modal-body">Your progress is automatically saved.</p>
      <div class="modal-actions-row">
        <button id="m-ex-no" class="btn-secondary">Stay</button>
        <button id="m-ex-yes" class="btn-danger">Exit</button>
      </div>
    `);
    $('m-ex-no').onclick = () => closeModal();
    $('m-ex-yes').onclick = () => {
      closeModal();
      Bridge.exitApp();
    };
  }

  function setAppPaused(isPaused) {
    appPaused = !!isPaused;
    Audio.setPaused(appPaused);
    if (gameCtrl) gameCtrl.setPaused(appPaused);
  }

  function wireEvents() {
    // Unlock Web Audio on first user tap anywhere
    document.addEventListener('pointerdown', () => Audio.unlock(), { once: true, passive: true });

    // Home
    $('btn-home-settings').addEventListener('click', () => {
      Audio.unlock();
      Audio.playTap();
      showScreen('settings');
    });
    $('btn-home-daily').addEventListener('click', () => {
      Audio.unlock();
      Audio.playTap();
      showDailyRewardDialog();
    });
    $('btn-home-play').addEventListener('click', () => {
      Audio.unlock();
      Audio.playTap();
      const save = Storage.get();
      const mId = save.lastMode || 'classic';
      const lv = save.currentLevel[mId] || 1;
      startLevel(mId, lv);
    });

    // Map
    $('btn-map-back').addEventListener('click', () => goBack());
    $('btn-map-skins').addEventListener('click', () => {
      Audio.playTap();
      showScreen('skins');
    });
    $('btn-map-more').addEventListener('click', () => {
      Audio.playTap();
      mapShownLimit = Math.min(CONFIG.MAX_LEVEL, mapShownLimit + 60);
      renderLevelMap();
    });

    // Skins
    $('btn-skins-back').addEventListener('click', () => goBack());

    // Settings
    $('btn-settings-back').addEventListener('click', () => goBack());

    // Game top & action bar
    $('btn-game-back').addEventListener('click', () => goBack());
    $('btn-act-undo').addEventListener('click', () => {
      if (!gameCtrl) return;
      const res = gameCtrl.undo();
      if (res === 'empty') {
        Audio.playInvalid();
        toast('Nothing to undo');
      } else if (res === 'no_undos') {
        Audio.playTap();
        showUndoPackDialog();
      }
    });
    $('btn-act-restart').addEventListener('click', () => {
      if (gameCtrl) gameCtrl.restartLevel();
    });
    $('btn-act-hint').addEventListener('click', () => {
      if (!gameCtrl) return;
      Audio.playTap();
      showHintOrSkipDialog();
    });
    $('btn-act-tube').addEventListener('click', () => {
      if (!gameCtrl) return;
      const st = gameCtrl.getState();
      if (st.extraTubeUsed) {
        toast('Extra tube already used');
        return;
      }
      Audio.playTap();
      showExtraTubeDialog();
    });
    $('btn-mystery-reveal').addEventListener('click', () => {
      if (!gameCtrl) return;
      Audio.playTap();
      if (Bridge.isAdsEnabled()) {
        Bridge.requestRewarded().then((earned) => {
          if (!earned) return;
          gameCtrl.revealAll();
        });
      } else {
        const cost = CONFIG.COIN_PRICES.revealAll;
        if (!Storage.spendCoins(cost)) {
          Audio.playInvalid();
          toast(`Need ${cost} coins`);
          return;
        }
        Audio.playCoin();
        updateCoinsUI();
        gameCtrl.revealAll();
      }
    });

    // Resize / layout change
    root.addEventListener('resize', () => {
      if (gameCtrl && currentScreen === 'game') gameCtrl.resize();
    });
    root.addEventListener('csm:layoutchange', () => {
      if (gameCtrl && currentScreen === 'game') gameCtrl.resize();
    });

    // Android GameBridge lifecycle & back events
    root.addEventListener('gamebridge:back', () => goBack());
    root.addEventListener('gamebridge:pause', () => setAppPaused(true));
    root.addEventListener('gamebridge:resume', () => setAppPaused(false));
    document.addEventListener('visibilitychange', () => {
      setAppPaused(document.hidden);
    });
  }

  CSM.UI = { toast };

  function boot() {
    Storage.load();
    Bridge.init();
    hydrateStaticIcons();
    wireEvents();
    updateCoinsUI();
    updateDailyDot();
    startSplashAnimation();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', boot);
  } else {
    boot();
  }
})(window);
