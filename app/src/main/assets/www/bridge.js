(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});
  const CONFIG = CSM.CONFIG;

  let bannerShown = false;
  let lastRewardedTime = 0;

  function setBannerHeight(px) {
    const h = Math.max(0, Number(px) || 0);
    document.documentElement.style.setProperty('--ad-h', `${h}px`);
    root.dispatchEvent(new CustomEvent('csm:layoutchange', { detail: { adHeight: h } }));
  }

  /**
   * Browser-preview mock bridge implementing the EXACT window.GameBridge contract.
   * Used ONLY when the Android wrapper has not injected window.GameBridge.
   */
  function createMockBridge() {
    let bannerEl = null;

    return {
      isNative: false,
      config: { ...CONFIG.AD_DEFAULTS },

      showBanner() {
        if (!this.config || !this.config.adsEnabled) return;
        if (!bannerEl) {
          bannerEl = document.createElement('div');
          bannerEl.className = 'mock-banner-ad';
          bannerEl.setAttribute('aria-label', 'Test Banner Ad');
          bannerEl.innerHTML = '<span>Test Banner Ad</span>';
          document.body.appendChild(bannerEl);
        }
        bannerEl.style.display = 'flex';
        root.dispatchEvent(new CustomEvent('gamebridge:banner', { detail: { height: 60 } }));
      },

      hideBanner() {
        if (bannerEl) bannerEl.style.display = 'none';
        root.dispatchEvent(new CustomEvent('gamebridge:banner', { detail: { height: 0 } }));
      },

      showInterstitial() {
        return new Promise((resolve) => {
          const overlay = document.createElement('div');
          overlay.className = 'mock-ad-overlay';
          overlay.innerHTML = `
            <div class="mock-ad-card">
              <div class="mock-ad-badge">TEST AD</div>
              <h2>Test Interstitial Ad</h2>
              <p>Preview placeholder for AdMob interstitial.</p>
              <button class="btn-secondary mock-ad-btn" disabled>Close in 2s</button>
            </div>
          `;
          document.body.appendChild(overlay);
          const btn = overlay.querySelector('button');
          let left = 2;
          const timer = root.setInterval(() => {
            left--;
            if (left <= 0) {
              root.clearInterval(timer);
              btn.disabled = false;
              btn.textContent = 'Close Ad';
            } else {
              btn.textContent = `Close in ${left}s`;
            }
          }, 1000);
          btn.addEventListener('click', () => {
            if (btn.disabled) return;
            root.clearInterval(timer);
            overlay.remove();
            resolve();
          });
        });
      },

      showRewarded() {
        return new Promise((resolve) => {
          let finished = false;
          let left = 3;
          const overlay = document.createElement('div');
          overlay.className = 'mock-ad-overlay';
          overlay.innerHTML = `
            <div class="mock-ad-card">
              <div class="mock-ad-badge rewarded">REWARDED TEST AD</div>
              <h2>Test Rewarded Ad</h2>
              <div class="mock-ad-countdown">3</div>
              <p>Finish watching to earn your reward.</p>
              <button class="btn-secondary mock-ad-btn" data-action="close">Close Early (No Reward)</button>
            </div>
          `;
          document.body.appendChild(overlay);
          const countEl = overlay.querySelector('.mock-ad-countdown');
          const btn = overlay.querySelector('button');

          const cleanup = (earned) => {
            if (finished) return;
            finished = true;
            root.clearInterval(timer);
            overlay.remove();
            resolve(earned);
          };

          const timer = root.setInterval(() => {
            left--;
            if (left <= 0) {
              countEl.textContent = '✓';
              countEl.classList.add('done');
              btn.className = 'btn-primary mock-ad-btn';
              btn.textContent = 'Claim Reward';
              btn.dataset.action = 'claim';
              root.clearInterval(timer);
            } else {
              countEl.textContent = String(left);
            }
          }, 1000);

          btn.addEventListener('click', () => {
            cleanup(btn.dataset.action === 'claim');
          });
        });
      },

      exitApp() {
        // No-op in browser preview
        if (CSM.UI && CSM.UI.toast) {
          CSM.UI.toast('Exit requested (no-op in browser preview)');
        }
      },
    };
  }

  function createNativeShim() {
    const pending = {};
    let seq = 0;
    root.__csmResolveAd = function (id, val) {
      const fn = pending[id];
      if (!fn) return;
      delete pending[id];
      fn(val);
    };
    return {
      isNative: true,
      config: { ...CONFIG.AD_DEFAULTS },
      showBanner() {
        root.NativeGameBridge.showBanner();
      },
      hideBanner() {
        root.NativeGameBridge.hideBanner();
      },
      showInterstitial() {
        return new Promise((resolve) => {
          const id = 'i_' + ++seq;
          pending[id] = () => resolve();
          root.NativeGameBridge.showInterstitial(id);
        });
      },
      showRewarded() {
        return new Promise((resolve) => {
          const id = 'r_' + ++seq;
          pending[id] = (ok) => resolve(ok === true);
          root.NativeGameBridge.showRewarded(id);
        });
      },
      exitApp() {
        root.NativeGameBridge.exitApp();
      },
    };
  }

  function ensureBridge() {
    if (!root.GameBridge) {
      root.GameBridge = root.NativeGameBridge ? createNativeShim() : createMockBridge();
    }
    if (!root.GameBridge.config) {
      root.GameBridge.config = { ...CONFIG.AD_DEFAULTS };
    }
  }

  function getConfig() {
    ensureBridge();
    return {
      ...CONFIG.AD_DEFAULTS,
      ...root.GameBridge.config,
    };
  }

  function isAdsEnabled() {
    return !!getConfig().adsEnabled;
  }

  function showBannerOnce() {
    if (bannerShown || !isAdsEnabled()) return;
    ensureBridge();
    bannerShown = true;
    try {
      root.GameBridge.showBanner();
    } catch (_err) {
      // Ignore
    }
  }

  function maybeShowInterstitial(completedLevel) {
    if (!isAdsEnabled()) return Promise.resolve();
    const cfg = getConfig();
    const save = CSM.Storage.get();

    // Never right after a rewarded ad (protect UX within 30s)
    if (Date.now() - lastRewardedTime < 30000) {
      return Promise.resolve();
    }

    save.winsSinceInterstitial = (save.winsSinceInterstitial || 0) + 1;
    CSM.Storage.save();

    if (completedLevel < (cfg.firstInterstitialLevel || 3)) {
      return Promise.resolve();
    }
    if (save.winsSinceInterstitial < (cfg.interstitialEvery || 3)) {
      return Promise.resolve();
    }

    const now = Date.now();
    const minGapMs = (cfg.interstitialMinGapSec || 90) * 1000;
    if (save.lastInterstitialAt && now - save.lastInterstitialAt < minGapMs) {
      return Promise.resolve();
    }

    save.winsSinceInterstitial = 0;
    save.lastInterstitialAt = now;
    CSM.Storage.save();

    CSM.Audio.setPaused(true);
    return Promise.resolve()
      .then(() => root.GameBridge.showInterstitial())
      .catch(() => {})
      .then(() => {
        CSM.Audio.setPaused(false);
      });
  }

  function requestRewarded() {
    if (!isAdsEnabled()) return Promise.resolve(false);
    ensureBridge();
    CSM.Audio.setPaused(true);
    return Promise.resolve()
      .then(() => root.GameBridge.showRewarded())
      .then((earned) => earned === true)
      .catch(() => false)
      .then((earned) => {
        CSM.Audio.setPaused(false);
        if (earned) {
          lastRewardedTime = Date.now();
        } else if (CSM.UI && CSM.UI.toast) {
          CSM.UI.toast('Ad not ready, try again');
        }
        return earned;
      });
  }

  function init() {
    ensureBridge();
    root.addEventListener('gamebridge:banner', (e) => {
      const h = e && e.detail && typeof e.detail.height === 'number' ? e.detail.height : 0;
      setBannerHeight(h);
    });
    if (!isAdsEnabled()) {
      setBannerHeight(0);
    }
  }

  CSM.Bridge = {
    init,
    getConfig,
    isAdsEnabled,
    showBannerOnce,
    hideBanner: () => {
      bannerShown = false;
      ensureBridge();
      try {
        root.GameBridge.hideBanner();
      } catch (_err) {
        // Ignore
      }
    },
    maybeShowInterstitial,
    requestRewarded,
    exitApp: () => {
      ensureBridge();
      try {
        root.GameBridge.exitApp();
      } catch (_err) {
        // Ignore
      }
    },
  };
})(window);
