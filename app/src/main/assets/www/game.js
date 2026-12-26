(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});
  const CONFIG = CSM.CONFIG;
  const Solver = CSM.Solver;
  const Renderer = CSM.Renderer;
  const Audio = CSM.Audio;

  function easeOutCubic(t) {
    return 1 - Math.pow(1 - t, 3);
  }

  function easeInOutCubic(t) {
    return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
  }

  function easeOutBack(t) {
    const c1 = 1.70158;
    const c3 = c1 + 1;
    return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
  }

  function createGame(canvas, callbacks) {
    const cb = callbacks || {};
    let ctx = canvas.getContext('2d');
    let rafId = null;
    let lastTs = 0;
    let time = 0;
    let active = false;
    let paused = false;

    let width = 360;
    let height = 560;
    let dpr = 1;

    // Level state
    let mode = CONFIG.MODES[0];
    let skin = mode.skins[0];
    let levelNum = 1;
    let capacity = CONFIG.TUBE_CAPACITY;
    let parMoves = 10;
    let initialTubes = [];
    let tubes = [];
    let revealed = []; // boolean[][] for Mystery mode
    let undoStack = [];
    let undosLeft = CONFIG.FREE_UNDOS_PER_LEVEL;
    let extraTubeUsed = false;
    let movesCount = 0;
    let selectedIdx = -1;
    let selectBounce = 0;
    let layout = null;
    let hintMove = null;
    let won = false;
    let lost = false;

    // Time Rush state
    let timeTotal = 60;
    let timeLeft = 60;
    let timerStarted = false;
    let lastCompleteAt = 0;
    let comboCount = 0;
    let lastTickSec = -1;

    // Tube visuals & micro-animations
    let tubeShakes = [];       // number (0..1 decay)
    let tubeCaps = [];         // number (0..1 progress)
    let tubeWobbles = [];      // number (0..1 decay for Water Sort)
    let completedFlags = [];   // boolean[]
    let revealAnims = [];      // { tubeIdx, slotIdx, t, dur }
    let activeAnim = null;     // ball flight OR liquid pour animation
    let particles = [];
    let floatTexts = [];

    function resize() {
      const rect = canvas.getBoundingClientRect();
      width = Math.max(240, rect.width || root.innerWidth);
      height = Math.max(240, rect.height || 520);
      dpr = Math.min(2.5, root.devicePixelRatio || 1);
      const targetW = Math.floor(width * dpr);
      const targetH = Math.floor(height * dpr);
      if (canvas.width !== targetW || canvas.height !== targetH) {
        canvas.width = targetW;
        canvas.height = targetH;
      }
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      if (tubes.length > 0) {
        layout = Renderer.computeLayout(tubes.length, width, height, capacity);
      }
    }

    function initRevealed(srcTubes) {
      return srcTubes.map((t) =>
        t.map((_, idx) => (!mode.mystery ? true : idx === t.length - 1))
      );
    }

    function syncTubeArrays() {
      tubeShakes = tubes.map(() => 0);
      tubeWobbles = tubes.map(() => 0);
      completedFlags = tubes.map((t) => Solver.isTubeComplete(t, capacity));
      tubeCaps = completedFlags.map((c) => (c ? 1 : 0));
    }

    function emitHud() {
      if (cb.onHudUpdate) {
        cb.onHudUpdate({
          mode,
          skin,
          level: levelNum,
          moves: movesCount,
          parMoves,
          undosLeft,
          extraTubeUsed,
          timeLeft,
          timeTotal,
          timerStarted,
          hasUnrevealed: hasUnrevealedItems(),
          won,
          lost,
        });
      }
    }

    function hasUnrevealedItems() {
      if (!mode.mystery) return false;
      for (let i = 0; i < tubes.length; i++) {
        for (let s = 0; s < tubes[i].length; s++) {
          if (!revealed[i] || !revealed[i][s]) return true;
        }
      }
      return false;
    }

    function loadLevel(modeId, level) {
      mode = CONFIG.getMode(modeId);
      const skinId = CSM.Storage.getSelectedSkin(mode.id);
      skin = CONFIG.getSkin(mode.id, skinId);
      levelNum = level;

      const generated = Solver.generateLevel(mode.id, levelNum);
      capacity = generated.capacity;
      parMoves = generated.parMoves;
      initialTubes = Solver.cloneTubes(generated.tubes);
      tubes = Solver.cloneTubes(generated.tubes);
      revealed = initRevealed(tubes);
      undoStack = [];
      undosLeft = CONFIG.FREE_UNDOS_PER_LEVEL;
      extraTubeUsed = false;
      movesCount = 0;
      selectedIdx = -1;
      selectBounce = 0;
      hintMove = null;
      won = false;
      lost = false;
      activeAnim = null;
      revealAnims = [];
      particles = [];
      floatTexts = [];

      // Time Rush reset
      timeTotal = CONFIG.getTimeRushSeconds(generated.colors);
      timeLeft = timeTotal;
      timerStarted = false;
      lastCompleteAt = 0;
      comboCount = 0;
      lastTickSec = -1;

      syncTubeArrays();
      resize();
      layout = Renderer.computeLayout(tubes.length, width, height, capacity);
      emitHud();
    }

    function restartLevel() {
      if (activeAnim) activeAnim = null;
      tubes = Solver.cloneTubes(initialTubes);
      revealed = initRevealed(tubes);
      undoStack = [];
      undosLeft = CONFIG.FREE_UNDOS_PER_LEVEL;
      extraTubeUsed = false;
      movesCount = 0;
      selectedIdx = -1;
      selectBounce = 0;
      hintMove = null;
      won = false;
      lost = false;
      revealAnims = [];
      particles = [];
      floatTexts = [];

      timeLeft = timeTotal;
      timerStarted = false;
      lastCompleteAt = 0;
      comboCount = 0;
      lastTickSec = -1;

      syncTubeArrays();
      layout = Renderer.computeLayout(tubes.length, width, height, capacity);
      Audio.playTap();
      emitHud();
    }

    function setSkin(skinId) {
      skin = CONFIG.getSkin(mode.id, skinId);
      emitHud();
    }

    function spawnBurst(x, y, colorHex, count) {
      for (let i = 0; i < count; i++) {
        const ang = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.4;
        const speed = 70 + Math.random() * 140;
        particles.push({
          x,
          y,
          vx: Math.cos(ang) * speed,
          vy: Math.sin(ang) * speed - 60,
          size: 3 + Math.random() * 4,
          color: i % 3 === 0 ? '#FFFFFF' : i % 2 === 0 ? '#FFD60A' : colorHex,
          life: 0,
          maxLife: 0.55 + Math.random() * 0.35,
          gravity: 260,
        });
      }
    }

    function spawnSplash(x, y, colorHex, count) {
      for (let i = 0; i < count; i++) {
        particles.push({
          x: x + (Math.random() - 0.5) * 8,
          y,
          vx: (Math.random() - 0.5) * 90,
          vy: -40 - Math.random() * 75,
          size: 2.2 + Math.random() * 2.5,
          color: colorHex,
          life: 0,
          maxLife: 0.32 + Math.random() * 0.2,
          gravity: 340,
        });
      }
    }

    function spawnFloatText(x, y, text, color) {
      floatTexts.push({
        x,
        y,
        text,
        color: color || '#FFD60A',
        life: 0,
        maxLife: 1.05,
      });
    }

    function snapshotState() {
      return {
        tubes: Solver.cloneTubes(tubes),
        revealed: revealed.map((r) => r.slice()),
        movesCount,
        completedFlags: completedFlags.slice(),
      };
    }

    function checkRevealTop(tubeIdx) {
      if (!mode.mystery) return;
      const t = tubes[tubeIdx];
      if (!t || t.length === 0) return;
      const topSlot = t.length - 1;
      if (!revealed[tubeIdx][topSlot]) {
        revealed[tubeIdx][topSlot] = true;
        revealAnims.push({ tubeIdx, slotIdx: topSlot, t: 0, dur: 0.34 });
        Audio.playReveal();
        const r = layout.rects[tubeIdx];
        if (r) {
          const pos = Renderer.getItemSlotPos(r, topSlot, capacity);
          const col = CONFIG.ITEM_COLORS[t[topSlot]] || CONFIG.ITEM_COLORS[0];
          spawnBurst(pos.x, pos.y, col.hex, 10);
        }
      }
    }

    function checkTubeComplete(tubeIdx) {
      const t = tubes[tubeIdx];
      if (!completedFlags[tubeIdx] && Solver.isTubeComplete(t, capacity)) {
        completedFlags[tubeIdx] = true;
        tubeCaps[tubeIdx] = 0.01;
        const r = layout.rects[tubeIdx];
        const col = CONFIG.ITEM_COLORS[t[0]] || CONFIG.ITEM_COLORS[0];
        Audio.playTubeComplete();
        if (r) {
          spawnBurst(r.x + r.w / 2, r.y + 8, col.hex, 20);
        }

        // Time Rush bonus & combo
        if (mode.timed && !won && !lost) {
          const now = time;
          if (lastCompleteAt > 0 && now - lastCompleteAt <= CONFIG.TIME_RUSH.comboWindowSec) {
            comboCount++;
          } else {
            comboCount = 1;
          }
          lastCompleteAt = now;
          const bonus = CONFIG.TIME_RUSH.tubeCompleteBonusSec;
          timeLeft = Math.min(timeTotal, timeLeft + bonus);
          if (r) {
            spawnFloatText(r.x + r.w / 2, r.y - 16, `+${bonus}s`, '#2EE59D');
            if (comboCount >= 2) {
              Audio.playCombo(comboCount);
              spawnFloatText(r.x + r.w / 2, r.y - 44, `Combo x${comboCount}!`, '#FFD60A');
            }
          }
        }
      }
    }

    function finishMoveChecks() {
      const analysis = Solver.analyzeBoard(tubes, mode.pourMode, capacity);
      if (analysis.isWon && !won) {
        won = true;
        selectedIdx = -1;
        hintMove = null;
        let stars = 1;
        if (mode.timed) {
          const ratio = timeTotal > 0 ? timeLeft / timeTotal : 0;
          if (ratio >= CONFIG.TIME_RUSH.star3TimeRatio) stars = 3;
          else if (ratio >= CONFIG.TIME_RUSH.star2TimeRatio) stars = 2;
        } else {
          if (movesCount <= parMoves) stars = 3;
          else if (movesCount <= Math.ceil(parMoves * 1.38)) stars = 2; // ~1.8x solver moves
        }
        Audio.playLevelWin();
        emitHud();
        root.setTimeout(() => {
          if (won && cb.onWin) {
            cb.onWin({
              modeId: mode.id,
              level: levelNum,
              stars,
              moves: movesCount,
              parMoves,
              timeLeft: Math.ceil(timeLeft),
            });
          }
        }, 420);
      } else if (!analysis.hasMoves && !won && !lost) {
        emitHud();
        if (cb.onNoMoves) {
          cb.onNoMoves();
        }
      } else {
        emitHud();
      }
    }

    function executeMove(fromIdx, toIdx) {
      const moveCount = Solver.getMoveCount(tubes, fromIdx, toIdx, capacity, mode.pourMode);
      if (moveCount <= 0) {
        tubeShakes[toIdx] = 1;
        Audio.playInvalid();
        selectedIdx = -1;
        return false;
      }

      if (mode.timed && !timerStarted) {
        timerStarted = true;
      }

      hintMove = null;
      undoStack.push(snapshotState());
      const movingColor = tubes[fromIdx][tubes[fromIdx].length - 1];
      const srcTopBefore = tubes[fromIdx].length - 1;
      const dstLenBefore = tubes[toIdx].length;
      movesCount++;
      selectedIdx = -1;

      if (mode.pourMode) {
        // Remove pouring layers from source logically right at animation start
        for (let i = 0; i < moveCount; i++) {
          tubes[fromIdx].pop();
        }
        const dur = 0.28 + moveCount * 0.14;
        activeAnim = {
          type: 'pour',
          fromIdx,
          toIdx,
          colorId: movingColor,
          count: moveCount,
          dstLenBefore,
          srcLenBefore: srcTopBefore + 1,
          t: 0,
          dur,
          applied: false,
          lastSplash: 0,
        };
        Audio.playPour(dur);
      } else {
        // Classic / Mystery / Time Rush ball flight arc
        tubes[fromIdx].pop();
        if (mode.mystery) {
          revealed[fromIdx].pop();
        }
        // Immediately reveal under-item after a slight beat
        checkRevealTop(fromIdx);

        activeAnim = {
          type: 'ball',
          fromIdx,
          toIdx,
          colorId: movingColor,
          fromSlot: srcTopBefore,
          toSlot: dstLenBefore,
          t: 0,
          dur: 0.26,
          startX: layout.rects[fromIdx].x + layout.rects[fromIdx].w / 2,
          startY: layout.rects[fromIdx].y - layout.rects[fromIdx].itemR * 0.95,
        };
      }

      emitHud();
      return true;
    }

    function handleTubeTap(idx) {
      if (won || lost || activeAnim) return;
      if (idx < 0 || idx >= tubes.length) return;

      Audio.unlock();

      if (selectedIdx === -1) {
        if (tubes[idx].length === 0) {
          Audio.playInvalid();
          tubeShakes[idx] = 0.7;
          return;
        }
        if (completedFlags[idx]) {
          Audio.playInvalid();
          tubeShakes[idx] = 0.6;
          return;
        }
        selectedIdx = idx;
        selectBounce = 1;
        Audio.playPick();
        return;
      }

      if (selectedIdx === idx) {
        selectedIdx = -1;
        Audio.playTap();
        return;
      }

      // If tapping another tube when move is invalid:
      if (!Solver.canMove(tubes, selectedIdx, idx, capacity)) {
        // Shake the invalid target and play soft buzz
        tubeShakes[idx] = 1;
        Audio.playInvalid();
        // If target has movable balls and is different, stay intuitive: drop selection
        selectedIdx = -1;
        return;
      }

      executeMove(selectedIdx, idx);
    }

    function handlePointerDown(e) {
      if (!active || paused || won || lost || !layout) return;
      if (activeAnim) return;
      const rect = canvas.getBoundingClientRect();
      const px = e.clientX - rect.left;
      const py = e.clientY - rect.top;

      for (let i = 0; i < layout.rects.length; i++) {
        const r = layout.rects[i];
        const hitPadX = Math.max(8, r.w * 0.14);
        const hitPadTop = Math.max(26, r.itemR * 1.5);
        const hitPadBot = 12;
        if (
          px >= r.x - hitPadX &&
          px <= r.x + r.w + hitPadX &&
          py >= r.y - hitPadTop &&
          py <= r.y + r.h + hitPadBot
        ) {
          handleTubeTap(i);
          return;
        }
      }

      // Tap empty space puts ball back
      if (selectedIdx !== -1) {
        selectedIdx = -1;
        Audio.playTap();
      }
    }

    function undo() {
      if (won || lost || activeAnim) return 'blocked';
      if (undoStack.length === 0) return 'empty';
      if (undosLeft <= 0) return 'no_undos';

      const prev = undoStack.pop();
      tubes = Solver.cloneTubes(prev.tubes);
      revealed = prev.revealed.map((r) => r.slice());
      movesCount = prev.movesCount;
      completedFlags = prev.completedFlags.slice();
      tubeCaps = completedFlags.map((c) => (c ? 1 : 0));
      undosLeft--;
      selectedIdx = -1;
      hintMove = null;
      Audio.playTap();
      emitHud();
      return 'ok';
    }

    function addUndos(count) {
      undosLeft += count;
      emitHud();
    }

    function addExtraTube() {
      if (extraTubeUsed || won || lost) return false;
      extraTubeUsed = true;
      tubes.push([]);
      revealed.push([]);
      tubeShakes.push(0);
      tubeWobbles.push(0);
      completedFlags.push(false);
      tubeCaps.push(0);
      layout = Renderer.computeLayout(tubes.length, width, height, capacity);
      selectedIdx = -1;
      hintMove = null;
      const r = layout.rects[tubes.length - 1];
      if (r) {
        spawnBurst(r.x + r.w / 2, r.y + r.h / 2, '#2EE59D', 14);
      }
      Audio.playTubeComplete();
      emitHud();
      return true;
    }

    function showHint() {
      if (won || lost || activeAnim) return false;
      selectedIdx = -1;
      const mv = Solver.findHintMove(tubes, mode.pourMode, capacity);
      if (!mv) {
        if (cb.onNoMoves) cb.onNoMoves();
        return false;
      }
      hintMove = mv;
      Audio.playTap();
      return true;
    }

    function revealAll() {
      if (!mode.mystery || won || lost) return false;
      let count = 0;
      for (let i = 0; i < tubes.length; i++) {
        for (let s = 0; s < tubes[i].length; s++) {
          if (!revealed[i][s]) {
            revealed[i][s] = true;
            revealAnims.push({ tubeIdx: i, slotIdx: s, t: 0, dur: 0.36 });
            count++;
          }
        }
      }
      if (count > 0) {
        Audio.playTubeComplete();
        emitHud();
        return true;
      }
      return false;
    }

    function addTimeSeconds(sec) {
      timeLeft = Math.min(timeTotal, timeLeft + sec);
      lost = false;
      timerStarted = true;
      lastTickSec = -1;
      spawnFloatText(width / 2, Math.max(80, height * 0.16), `+${sec}s`, '#2EE59D');
      Audio.playCoin();
      emitHud();
    }

    function update(dt) {
      time += dt;

      if (selectBounce > 0) {
        selectBounce = Math.max(0, selectBounce - dt * 5);
      }

      // Time Rush countdown
      if (mode.timed && timerStarted && !won && !lost) {
        timeLeft = Math.max(0, timeLeft - dt);
        if (timeLeft <= 10 && timeLeft > 0) {
          const secCeil = Math.ceil(timeLeft);
          if (secCeil !== lastTickSec) {
            lastTickSec = secCeil;
            Audio.playTick();
          }
        }
        if (timeLeft <= 0) {
          lost = true;
          selectedIdx = -1;
          activeAnim = null;
          Audio.playInvalid();
          emitHud();
          if (cb.onTimeUp) cb.onTimeUp();
        } else {
          if (cb.onTimerTick) cb.onTimerTick(timeLeft, timeTotal);
        }
      }

      // Tube shakes & wobbles & cap close
      for (let i = 0; i < tubes.length; i++) {
        if (tubeShakes[i] > 0) tubeShakes[i] = Math.max(0, tubeShakes[i] - dt * 3.8);
        if (tubeWobbles[i] > 0) tubeWobbles[i] = Math.max(0, tubeWobbles[i] - dt * 1.4);
        if (completedFlags[i] && tubeCaps[i] < 1) {
          tubeCaps[i] = Math.min(1, tubeCaps[i] + dt * 4.2);
        }
      }

      // Reveal flip-pop animations
      for (let i = revealAnims.length - 1; i >= 0; i--) {
        revealAnims[i].t += dt;
        if (revealAnims[i].t >= revealAnims[i].dur) {
          revealAnims.splice(i, 1);
        }
      }

      // Active move animation
      if (activeAnim) {
        activeAnim.t += dt;
        const p = Math.min(1, activeAnim.t / activeAnim.dur);

        if (activeAnim.type === 'ball') {
          if (p >= 1) {
            tubes[activeAnim.toIdx].push(activeAnim.colorId);
            if (mode.mystery) {
              revealed[activeAnim.toIdx].push(true);
            }
            const toIdx = activeAnim.toIdx;
            activeAnim = null;
            Audio.playDrop();
            checkTubeComplete(toIdx);
            finishMoveChecks();
          }
        } else if (activeAnim.type === 'pour') {
          const dstRect = layout.rects[activeAnim.toIdx];
          const col = CONFIG.ITEM_COLORS[activeAnim.colorId] || CONFIG.ITEM_COLORS[0];

          // Liquid stream splash timing during middle phase (0.28..0.82)
          if (p >= 0.28 && p <= 0.82) {
            tubeWobbles[activeAnim.toIdx] = Math.min(1, tubeWobbles[activeAnim.toIdx] + dt * 4);
            if (activeAnim.t - activeAnim.lastSplash > 0.065 && dstRect) {
              activeAnim.lastSplash = activeAnim.t;
              const innerH = dstRect.h - Math.max(18, dstRect.h * 0.14);
              const fillFrac = (p - 0.28) / 0.54;
              const currentLayers = activeAnim.dstLenBefore + activeAnim.count * fillFrac;
              const surfY = dstRect.y + dstRect.h - 4 - (currentLayers / capacity) * innerH;
              spawnSplash(dstRect.x + dstRect.w / 2, surfY, col.hex, 2);
            }
          }

          if (p >= 1) {
            for (let i = 0; i < activeAnim.count; i++) {
              tubes[activeAnim.toIdx].push(activeAnim.colorId);
            }
            const toIdx = activeAnim.toIdx;
            tubeWobbles[toIdx] = 0.85;
            activeAnim = null;
            checkTubeComplete(toIdx);
            finishMoveChecks();
          }
        }
      }

      // Particles
      for (let i = particles.length - 1; i >= 0; i--) {
        const pt = particles[i];
        pt.life += dt;
        if (pt.life >= pt.maxLife) {
          particles.splice(i, 1);
          continue;
        }
        pt.vy += pt.gravity * dt;
        pt.x += pt.vx * dt;
        pt.y += pt.vy * dt;
      }

      // Floating world-space texts
      for (let i = floatTexts.length - 1; i >= 0; i--) {
        const ft = floatTexts[i];
        ft.life += dt;
        ft.y -= dt * 36;
        if (ft.life >= ft.maxLife) {
          floatTexts.splice(i, 1);
        }
      }
    }

    function getRevealScale(tubeIdx, slotIdx) {
      for (let i = 0; i < revealAnims.length; i++) {
        const a = revealAnims[i];
        if (a.tubeIdx === tubeIdx && a.slotIdx === slotIdx) {
          const p = Math.min(1, a.t / a.dur);
          if (p < 0.45) {
            return { sx: 1 - p * 1.9, sy: 1 + p * 0.15, showHidden: true };
          }
          const q = (p - 0.45) / 0.55;
          const pop = easeOutBack(q);
          return { sx: Math.max(0.05, pop), sy: 0.9 + pop * 0.1, showHidden: false };
        }
      }
      return null;
    }

    function draw() {
      Renderer.drawBackground(ctx, width, height, skin.id, time);
      if (!layout) return;

      const colorBlind = CSM.Storage.get().settings.colorBlind;
      const pouringSrcIdx = activeAnim && activeAnim.type === 'pour' ? activeAnim.fromIdx : -1;

      // Draw all non-pouring tubes
      for (let i = 0; i < tubes.length; i++) {
        if (i === pouringSrcIdx) continue;
        const r = layout.rects[i];
        const shakeX = tubeShakes[i] > 0 ? Math.sin(tubeShakes[i] * Math.PI * 6) * 7 * tubeShakes[i] : 0;
        const tx = r.x + shakeX;
        const ty = r.y;

        Renderer.drawContainer(ctx, tx, ty, r.w, r.h, skin.id, {
          drawBackOnly: true,
          selected: selectedIdx === i,
          time,
        });

        if (mode.pourMode) {
          // If this tube is receiving a pour, draw growing layers smoothly
          let renderLayers = tubes[i];
          let topOverride = undefined;
          if (activeAnim && activeAnim.type === 'pour' && i === activeAnim.toIdx) {
            const p = Math.min(1, activeAnim.t / activeAnim.dur);
            const fillProg = Math.max(0, Math.min(1, (p - 0.28) / 0.54));
            if (fillProg > 0) {
              const totalAdded = activeAnim.count * fillProg;
              const fullCount = Math.floor(totalAdded);
              const partial = totalAdded - fullCount;
              renderLayers = tubes[i].slice();
              for (let k = 0; k < fullCount; k++) renderLayers.push(activeAnim.colorId);
              if (partial > 0.02) {
                renderLayers.push(activeAnim.colorId);
                topOverride = partial;
              }
            }
          }
          Renderer.drawLiquidLayers(ctx, tx, ty, r.w, r.h, capacity, renderLayers, skin.id, {
            time,
            wobble: tubeWobbles[i],
            colorBlind,
            topFillOverride: topOverride,
          });
        } else {
          // Ball / Gem / Planet / Coin items
          const items = tubes[i];
          for (let s = 0; s < items.length; s++) {
            const isLifted = selectedIdx === i && s === items.length - 1;
            const pos = Renderer.getItemSlotPos({ x: tx, y: ty, w: r.w, h: r.h, itemR: r.itemR }, s, capacity);
            let drawY = pos.y;
            if (isLifted) {
              const bounce = Math.sin((1 - selectBounce) * Math.PI) * -10 * selectBounce;
              const idleBob = Math.sin(time * 5) * 2.5;
              drawY = ty - r.itemR * 1.15 + bounce + idleBob;
            }
            const hidden = mode.mystery && (!revealed[i] || !revealed[i][s]);
            const rev = getRevealScale(i, s);
            Renderer.drawItem(ctx, pos.x, drawY, r.itemR, items[s], skin.id, {
              hidden: rev ? rev.showHidden : hidden,
              scaleX: rev ? rev.sx : 1,
              scaleY: rev ? rev.sy : 1,
              colorBlind,
              time,
            });
          }
        }

        Renderer.drawContainer(ctx, tx, ty, r.w, r.h, skin.id, {
          selected: selectedIdx === i,
          completed: completedFlags[i],
          capProgress: easeOutBack(Math.min(1, tubeCaps[i])),
          time,
        });
      }

      // Draw lifted/tilted pouring bottle + continuous liquid stream
      if (activeAnim && activeAnim.type === 'pour') {
        const srcRect = layout.rects[activeAnim.fromIdx];
        const dstRect = layout.rects[activeAnim.toIdx];
        const p = Math.min(1, activeAnim.t / activeAnim.dur);
        const col = CONFIG.ITEM_COLORS[activeAnim.colorId] || CONFIG.ITEM_COLORS[0];

        const goRight = dstRect.x >= srcRect.x;
        const dir = goRight ? 1 : -1;
        const hoverX = dstRect.x + dstRect.w / 2 - dir * (srcRect.w * 0.92);
        const hoverY = dstRect.y - srcRect.h * 0.34;

        let bx, by, rot;
        if (p < 0.28) {
          const e = easeInOutCubic(p / 0.28);
          bx = srcRect.x + srcRect.w / 2 + (hoverX - (srcRect.x + srcRect.w / 2)) * e;
          by = srcRect.y + srcRect.h / 2 + (hoverY - (srcRect.y + srcRect.h / 2)) * e;
          rot = dir * 0.95 * e;
        } else if (p <= 0.82) {
          bx = hoverX;
          by = hoverY;
          const pourEase = (p - 0.28) / 0.54;
          rot = dir * (0.95 + Math.sin(pourEase * Math.PI) * 0.18);
        } else {
          const e = easeInOutCubic((p - 0.82) / 0.18);
          bx = hoverX + (srcRect.x + srcRect.w / 2 - hoverX) * e;
          by = hoverY + (srcRect.y + srcRect.h / 2 - hoverY) * e;
          rot = dir * 0.95 * (1 - e);
        }

        // Liquid stream from tilted rim into target tube
        if (p >= 0.28 && p <= 0.82) {
          const rimX = bx + dir * (Math.sin(Math.abs(rot)) * srcRect.h * 0.48);
          const rimY = by - Math.cos(Math.abs(rot)) * srcRect.h * 0.48;
          const targetX = dstRect.x + dstRect.w / 2;
          const fillProg = (p - 0.28) / 0.54;
          const innerH = dstRect.h - Math.max(18, dstRect.h * 0.14);
          const curLayers = activeAnim.dstLenBefore + activeAnim.count * fillProg;
          const targetY = dstRect.y + dstRect.h - 4 - (curLayers / capacity) * innerH;

          ctx.save();
          ctx.strokeStyle = col.hex;
          ctx.lineWidth = Math.max(5, dstRect.w * 0.14);
          ctx.lineCap = 'round';
          ctx.shadowColor = col.hex;
          ctx.shadowBlur = skin.id === 'water_neon' ? 12 : 4;
          ctx.beginPath();
          ctx.moveTo(rimX, rimY);
          ctx.quadraticCurveTo(targetX, rimY + 6, targetX, targetY);
          ctx.stroke();

          ctx.strokeStyle = 'rgba(255,255,255,0.48)';
          ctx.lineWidth = Math.max(1.8, dstRect.w * 0.045);
          ctx.stroke();
          ctx.restore();
        }

        // Compute draining layers in the tilted bottle
        const fillProg = p < 0.28 ? 0 : p > 0.82 ? 1 : (p - 0.28) / 0.54;
        const srcLayers = tubes[activeAnim.fromIdx].slice();
        const remain = activeAnim.count * (1 - fillProg);
        const fullRem = Math.floor(remain);
        const partRem = remain - fullRem;
        for (let k = 0; k < fullRem; k++) srcLayers.push(activeAnim.colorId);
        let srcTopOv = undefined;
        if (partRem > 0.02) {
          srcLayers.push(activeAnim.colorId);
          srcTopOv = partRem;
        }

        ctx.save();
        ctx.translate(bx, by);
        ctx.rotate(rot);
        Renderer.drawContainer(ctx, -srcRect.w / 2, -srcRect.h / 2, srcRect.w, srcRect.h, skin.id, {
          drawBackOnly: true,
          time,
        });
        Renderer.drawLiquidLayers(ctx, -srcRect.w / 2, -srcRect.h / 2, srcRect.w, srcRect.h, capacity, srcLayers, skin.id, {
          time,
          wobble: 0.45,
          colorBlind,
          topFillOverride: srcTopOv,
        });
        Renderer.drawContainer(ctx, -srcRect.w / 2, -srcRect.h / 2, srcRect.w, srcRect.h, skin.id, {
          selected: true,
          time,
        });
        ctx.restore();
      }

      // Flying ball parabolic arc animation
      if (activeAnim && activeAnim.type === 'ball') {
        const dstRect = layout.rects[activeAnim.toIdx];
        const endPos = Renderer.getItemSlotPos(dstRect, activeAnim.toSlot, capacity);
        const apexY = Math.min(activeAnim.startY, dstRect.y - dstRect.itemR * 1.65) - 24;
        const p = Math.min(1, activeAnim.t / activeAnim.dur);

        let fx, fy, sx = 1, sy = 1;
        if (p < 0.68) {
          const e = easeInOutCubic(p / 0.68);
          fx = activeAnim.startX + (endPos.x - activeAnim.startX) * e;
          const baseArcY = activeAnim.startY + (dstRect.y - dstRect.itemR * 0.9 - activeAnim.startY) * e;
          fy = baseArcY - Math.sin(e * Math.PI) * Math.max(24, Math.abs(baseArcY - apexY));
        } else {
          const e = easeOutCubic((p - 0.68) / 0.32);
          fx = endPos.x;
          fy = dstRect.y - dstRect.itemR * 0.9 + (endPos.y - (dstRect.y - dstRect.itemR * 0.9)) * e;
          // Subtle landing squash
          if (e > 0.85) {
            sx = 1.08;
            sy = 0.92;
          }
        }
        Renderer.drawItem(ctx, fx, fy, dstRect.itemR, activeAnim.colorId, skin.id, {
          scaleX: sx,
          scaleY: sy,
          colorBlind,
          time,
        });
      }

      // Pulsing hint arrow
      if (hintMove && layout.rects[hintMove.from] && layout.rects[hintMove.to]) {
        Renderer.drawHintArrow(ctx, layout.rects[hintMove.from], layout.rects[hintMove.to], time);
      }

      // Sparkles & splash particles
      for (let i = 0; i < particles.length; i++) {
        const pt = particles[i];
        const alpha = 1 - pt.life / pt.maxLife;
        ctx.save();
        ctx.globalAlpha = Math.max(0, alpha);
        ctx.fillStyle = pt.color;
        ctx.beginPath();
        ctx.arc(pt.x, pt.y, pt.size * (0.4 + 0.6 * alpha), 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }

      // Floating world-space popups (+3s, Combo x2!)
      for (let i = 0; i < floatTexts.length; i++) {
        const ft = floatTexts[i];
        const p = ft.life / ft.maxLife;
        const alpha = p < 0.2 ? p / 0.2 : 1 - (p - 0.2) / 0.8;
        ctx.save();
        ctx.globalAlpha = Math.max(0, alpha);
        ctx.font = '900 22px system-ui, -apple-system, sans-serif';
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.strokeStyle = 'rgba(0,0,0,0.65)';
        ctx.lineWidth = 5;
        ctx.strokeText(ft.text, ft.x, ft.y);
        ctx.fillStyle = ft.color;
        ctx.fillText(ft.text, ft.x, ft.y);
        ctx.restore();
      }
    }

    function loop(ts) {
      if (!active) return;
      if (!lastTs) lastTs = ts;
      const dt = Math.min(0.05, Math.max(0, (ts - lastTs) / 1000));
      lastTs = ts;

      if (!paused) {
        update(dt);
        draw();
      }
      rafId = root.requestAnimationFrame(loop);
    }

    function start() {
      if (active) return;
      active = true;
      paused = false;
      lastTs = 0;
      resize();
      rafId = root.requestAnimationFrame(loop);
    }

    function stop() {
      active = false;
      if (rafId) {
        root.cancelAnimationFrame(rafId);
        rafId = null;
      }
    }

    function setPaused(p) {
      paused = !!p;
      if (!paused) {
        lastTs = 0;
      }
    }

    canvas.addEventListener('pointerdown', handlePointerDown);

    return {
      loadLevel,
      restartLevel,
      setSkin,
      resize,
      start,
      stop,
      setPaused,
      undo,
      addUndos,
      addExtraTube,
      showHint,
      revealAll,
      addTimeSeconds,
      getState: () => ({
        modeId: mode.id,
        level: levelNum,
        undosLeft,
        extraTubeUsed,
        undoAvailable: undoStack.length > 0,
        movesCount,
        parMoves,
        won,
        lost,
      }),
    };
  }

  CSM.createGame = createGame;
})(window);
