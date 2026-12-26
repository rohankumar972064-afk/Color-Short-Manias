(function (root) {
  'use strict';

  const CSM = (root.CSM = root.CSM || {});
  const CONFIG = CSM.CONFIG;

  function roundRectPath(ctx, x, y, w, h, r) {
    const rad = Math.min(r, w / 2, h / 2);
    ctx.beginPath();
    ctx.moveTo(x + rad, y);
    ctx.lineTo(x + w - rad, y);
    ctx.quadraticCurveTo(x + w, y, x + w, y + rad);
    ctx.lineTo(x + w, y + h - rad);
    ctx.quadraticCurveTo(x + w, y + h, x + w - rad, y + h);
    ctx.lineTo(x + rad, y + h);
    ctx.quadraticCurveTo(x, y + h, x, y + h - rad);
    ctx.lineTo(x, y + rad);
    ctx.quadraticCurveTo(x, y, x + rad, y);
    ctx.closePath();
  }

  function tubeShapePath(ctx, x, y, w, h, skinId) {
    if (skinId === 'water_juice') {
      // Slightly tapered fresh juice glass
      const inset = w * 0.09;
      const br = w * 0.18;
      ctx.beginPath();
      ctx.moveTo(x, y);
      ctx.lineTo(x + w, y);
      ctx.lineTo(x + w - inset, y + h - br);
      ctx.quadraticCurveTo(x + w - inset, y + h, x + w - inset - br, y + h);
      ctx.lineTo(x + inset + br, y + h);
      ctx.quadraticCurveTo(x + inset, y + h, x + inset, y + h - br);
      ctx.closePath();
      return;
    }
    if (skinId === 'classic_candy') {
      // Rounded plump candy jar
      const r = w * 0.34;
      ctx.beginPath();
      ctx.moveTo(x + w * 0.08, y);
      ctx.lineTo(x + w * 0.92, y);
      ctx.quadraticCurveTo(x + w, y + h * 0.16, x + w, y + h * 0.35);
      ctx.lineTo(x + w, y + h - r);
      ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
      ctx.lineTo(x + r, y + h);
      ctx.quadraticCurveTo(x, y + h, x, y + h - r);
      ctx.lineTo(x, y + h * 0.35);
      ctx.quadraticCurveTo(x, y + h * 0.16, x + w * 0.08, y);
      ctx.closePath();
      return;
    }
    // Classic rounded-bottom glass tube / vial
    const r = w * 0.48;
    ctx.beginPath();
    ctx.moveTo(x, y);
    ctx.lineTo(x + w, y);
    ctx.lineTo(x + w, y + h - r);
    ctx.arc(x + w / 2, y + h - r, r, 0, Math.PI, false);
    ctx.closePath();
  }

  function hexToRgba(hex, a) {
    const clean = hex.replace('#', '');
    const num = parseInt(clean, 16);
    const r = (num >> 16) & 255;
    const g = (num >> 8) & 255;
    const b = num & 255;
    return `rgba(${r},${g},${b},${a})`;
  }

  // Unique symbol for Color-Blind mode
  function drawColorSymbol(ctx, cx, cy, size, symbolName, darkBg) {
    ctx.save();
    ctx.translate(cx, cy);
    ctx.fillStyle = darkBg ? 'rgba(255,255,255,0.94)' : 'rgba(15,20,45,0.88)';
    ctx.strokeStyle = darkBg ? 'rgba(0,0,0,0.45)' : 'rgba(255,255,255,0.85)';
    ctx.lineWidth = Math.max(1.2, size * 0.14);
    ctx.lineJoin = 'round';
    ctx.lineCap = 'round';

    const s = size * 0.44;
    ctx.beginPath();
    switch (symbolName) {
      case 'circle':
        ctx.arc(0, 0, s * 0.85, 0, Math.PI * 2);
        break;
      case 'triangle':
        ctx.moveTo(0, -s);
        ctx.lineTo(s * 0.95, s * 0.78);
        ctx.lineTo(-s * 0.95, s * 0.78);
        ctx.closePath();
        break;
      case 'square':
        ctx.rect(-s * 0.76, -s * 0.76, s * 1.52, s * 1.52);
        break;
      case 'diamond':
        ctx.moveTo(0, -s * 1.05);
        ctx.lineTo(s * 0.85, 0);
        ctx.lineTo(0, s * 1.05);
        ctx.lineTo(-s * 0.85, 0);
        ctx.closePath();
        break;
      case 'star':
        for (let i = 0; i < 10; i++) {
          const rad = i % 2 === 0 ? s * 1.05 : s * 0.46;
          const ang = (i * Math.PI) / 5 - Math.PI / 2;
          if (i === 0) ctx.moveTo(Math.cos(ang) * rad, Math.sin(ang) * rad);
          else ctx.lineTo(Math.cos(ang) * rad, Math.sin(ang) * rad);
        }
        ctx.closePath();
        break;
      case 'cross': {
        const w = s * 0.34;
        ctx.moveTo(-w, -s);
        ctx.lineTo(w, -s);
        ctx.lineTo(w, -w);
        ctx.lineTo(s, -w);
        ctx.lineTo(s, w);
        ctx.lineTo(w, w);
        ctx.lineTo(w, s);
        ctx.lineTo(-w, s);
        ctx.lineTo(-w, w);
        ctx.lineTo(-s, w);
        ctx.lineTo(-s, -w);
        ctx.lineTo(-w, -w);
        ctx.closePath();
        break;
      }
      case 'ring':
        ctx.arc(0, 0, s * 0.86, 0, Math.PI * 2);
        ctx.stroke();
        ctx.restore();
        return;
      case 'heart':
        ctx.moveTo(0, s * 0.88);
        ctx.bezierCurveTo(-s * 1.25, s * 0.1, -s * 1.1, -s * 0.9, 0, -s * 0.3);
        ctx.bezierCurveTo(s * 1.1, -s * 0.9, s * 1.25, s * 0.1, 0, s * 0.88);
        ctx.closePath();
        break;
      case 'plusX':
        ctx.moveTo(-s * 0.72, -s * 0.72);
        ctx.lineTo(s * 0.72, s * 0.72);
        ctx.moveTo(s * 0.72, -s * 0.72);
        ctx.lineTo(-s * 0.72, s * 0.72);
        ctx.lineWidth = Math.max(2, size * 0.2);
        ctx.stroke();
        ctx.restore();
        return;
      case 'bar':
        ctx.rect(-s * 0.92, -s * 0.32, s * 1.84, s * 0.64);
        break;
      case 'crescent':
        ctx.arc(0, 0, s * 0.88, 0.35 * Math.PI, 1.65 * Math.PI, false);
        ctx.quadraticCurveTo(-s * 0.15, 0, Math.cos(0.35 * Math.PI) * s * 0.88, Math.sin(0.35 * Math.PI) * s * 0.88);
        ctx.closePath();
        break;
      case 'hex':
      default:
        for (let i = 0; i < 6; i++) {
          const ang = (i * Math.PI) / 3 - Math.PI / 6;
          if (i === 0) ctx.moveTo(Math.cos(ang) * s, Math.sin(ang) * s);
          else ctx.lineTo(Math.cos(ang) * s, Math.sin(ang) * s);
        }
        ctx.closePath();
        break;
    }
    ctx.stroke();
    ctx.fill();
    ctx.restore();
  }

  function needsLightSymbol(hex) {
    // Yellow & lime are bright -> dark symbol; others -> white symbol
    const upper = hex.toUpperCase();
    return upper !== '#FFD60A' && upper !== '#9BE564';
  }

  // Unique cut gemstone path for Royal Gems skin
  function traceGemShape(ctx, r, gemType) {
    ctx.beginPath();
    switch (gemType) {
      case 'diamond':
        ctx.moveTo(0, -r * 1.02);
        ctx.lineTo(r * 0.94, 0);
        ctx.lineTo(0, r * 1.02);
        ctx.lineTo(-r * 0.94, 0);
        ctx.closePath();
        break;
      case 'kite':
        ctx.moveTo(0, -r * 1.04);
        ctx.lineTo(r * 0.88, -r * 0.18);
        ctx.lineTo(0, r * 1.04);
        ctx.lineTo(-r * 0.88, -r * 0.18);
        ctx.closePath();
        break;
      case 'octa': {
        const c = r * 0.42;
        const a = r * 0.95;
        ctx.moveTo(-c, -a);
        ctx.lineTo(c, -a);
        ctx.lineTo(a, -c);
        ctx.lineTo(a, c);
        ctx.lineTo(c, a);
        ctx.lineTo(-c, a);
        ctx.lineTo(-a, c);
        ctx.lineTo(-a, -c);
        ctx.closePath();
        break;
      }
      case 'shield':
        ctx.moveTo(0, -r * 0.98);
        ctx.lineTo(r * 0.88, -r * 0.56);
        ctx.lineTo(r * 0.72, r * 0.42);
        ctx.lineTo(0, r * 1.02);
        ctx.lineTo(-r * 0.72, r * 0.42);
        ctx.lineTo(-r * 0.88, -r * 0.56);
        ctx.closePath();
        break;
      case 'emerald':
        roundRectPath(ctx, -r * 0.86, -r * 0.92, r * 1.72, r * 1.84, r * 0.25);
        return;
      case 'hex':
        for (let i = 0; i < 6; i++) {
          const ang = (i * Math.PI) / 3 - Math.PI / 2;
          if (i === 0) ctx.moveTo(Math.cos(ang) * r * 0.98, Math.sin(ang) * r * 0.98);
          else ctx.lineTo(Math.cos(ang) * r * 0.98, Math.sin(ang) * r * 0.98);
        }
        ctx.closePath();
        break;
      case 'marquise':
        ctx.moveTo(0, -r * 1.05);
        ctx.quadraticCurveTo(r * 1.15, 0, 0, r * 1.05);
        ctx.quadraticCurveTo(-r * 1.15, 0, 0, -r * 1.05);
        ctx.closePath();
        break;
      case 'penta':
        for (let i = 0; i < 5; i++) {
          const ang = (i * Math.PI * 2) / 5 - Math.PI / 2;
          if (i === 0) ctx.moveTo(Math.cos(ang) * r * 0.98, Math.sin(ang) * r * 0.98);
          else ctx.lineTo(Math.cos(ang) * r * 0.98, Math.sin(ang) * r * 0.98);
        }
        ctx.closePath();
        break;
      case 'trapez':
        ctx.moveTo(-r * 0.62, -r * 0.86);
        ctx.lineTo(r * 0.62, -r * 0.86);
        ctx.lineTo(r * 0.98, r * 0.78);
        ctx.lineTo(-r * 0.98, r * 0.78);
        ctx.closePath();
        break;
      case 'crown':
        ctx.moveTo(-r * 0.65, -r * 0.86);
        ctx.lineTo(r * 0.65, -r * 0.86);
        ctx.lineTo(r * 1.0, -r * 0.1);
        ctx.lineTo(0, r * 0.98);
        ctx.lineTo(-r * 1.0, -r * 0.1);
        ctx.closePath();
        break;
      case 'heartGem':
        ctx.moveTo(0, r * 0.96);
        ctx.bezierCurveTo(-r * 1.32, r * 0.18, -r * 1.12, -r * 0.98, 0, -r * 0.34);
        ctx.bezierCurveTo(r * 1.12, -r * 0.98, r * 1.32, r * 0.18, 0, r * 0.96);
        ctx.closePath();
        break;
      case 'cushion':
      default:
        roundRectPath(ctx, -r * 0.88, -r * 0.88, r * 1.76, r * 1.76, r * 0.56);
        return;
    }
  }

  // Animated skin-specific full-screen canvas background
  function drawBackground(ctx, w, h, skinId, time) {
    const t = time || 0;
    let grad;

    if (skinId === 'classic_candy') {
      grad = ctx.createLinearGradient(0, 0, w * 0.4, h);
      grad.addColorStop(0, '#FFD6E8');
      grad.addColorStop(0.52, '#FFF1F7');
      grad.addColorStop(1, '#CCFBF1');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      // Soft pastel floating bokeh dots
      const dots = [
        [0.14, 0.2, 58, 'rgba(244,114,182,0.16)'],
        [0.84, 0.18, 72, 'rgba(45,212,191,0.16)'],
        [0.24, 0.72, 86, 'rgba(251,191,36,0.13)'],
        [0.78, 0.68, 66, 'rgba(167,139,250,0.15)'],
      ];
      dots.forEach(([px, py, r, col], i) => {
        const dx = Math.sin(t * 0.5 + i * 1.7) * 14;
        const dy = Math.cos(t * 0.4 + i * 2.1) * 12;
        ctx.fillStyle = col;
        ctx.beginPath();
        ctx.arc(w * px + dx, h * py + dy, r, 0, Math.PI * 2);
        ctx.fill();
      });
      return;
    }

    if (skinId === 'water_neon') {
      grad = ctx.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#041118');
      grad.addColorStop(0.6, '#08202B');
      grad.addColorStop(1, '#04151D');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      // Subtle lab grid
      ctx.save();
      ctx.strokeStyle = 'rgba(34,211,238,0.065)';
      ctx.lineWidth = 1;
      const step = 38;
      for (let x = 0; x < w; x += step) {
        ctx.beginPath();
        ctx.moveTo(x, 0);
        ctx.lineTo(x, h);
        ctx.stroke();
      }
      for (let y = 0; y < h; y += step) {
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(w, y);
        ctx.stroke();
      }
      // Rising ambient bubbles
      for (let i = 0; i < 16; i++) {
        const bx = ((i * 73.1 + Math.sin(t * 0.8 + i) * 14) % w + w) % w;
        const speed = 18 + (i % 5) * 9;
        const by = h - (((t * speed + i * 97) % (h + 60)) - 30);
        const br = 2.5 + (i % 4) * 2.1;
        ctx.strokeStyle = i % 2 === 0 ? 'rgba(34,211,238,0.22)' : 'rgba(46,229,157,0.18)';
        ctx.lineWidth = 1.2;
        ctx.beginPath();
        ctx.arc(bx, by, br, 0, Math.PI * 2);
        ctx.stroke();
      }
      ctx.restore();
      return;
    }

    if (skinId === 'water_juice') {
      grad = ctx.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#FFF8DF');
      grad.addColorStop(0.55, '#F2FDE9');
      grad.addColorStop(1, '#D6F5E3');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      const blobs = [
        [0.12, 0.25, 92, 'rgba(255,168,38,0.14)'],
        [0.88, 0.3, 84, 'rgba(74,222,128,0.14)'],
        [0.5, 0.85, 130, 'rgba(253,224,71,0.14)'],
      ];
      blobs.forEach(([px, py, r, col], i) => {
        ctx.fillStyle = col;
        ctx.beginPath();
        ctx.arc(w * px + Math.sin(t * 0.4 + i) * 12, h * py + Math.cos(t * 0.3 + i) * 8, r, 0, Math.PI * 2);
        ctx.fill();
      });
      return;
    }

    if (skinId === 'mystery_gems') {
      grad = ctx.createRadialGradient(w * 0.5, h * 0.28, 20, w * 0.5, h * 0.5, Math.max(w, h) * 0.85);
      grad.addColorStop(0, '#441B72');
      grad.addColorStop(0.55, '#260E45');
      grad.addColorStop(1, '#120522');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      // Soft diamond sparkles
      for (let i = 0; i < 18; i++) {
        const sx = ((i * 89.3) % 100) / 100 * w;
        const sy = ((i * 53.7) % 100) / 100 * h;
        const pulse = 0.25 + 0.75 * Math.pow(Math.max(0, Math.sin(t * 1.6 + i * 1.9)), 3);
        const sr = 3 + (i % 3) * 1.8;
        ctx.save();
        ctx.translate(sx, sy);
        ctx.fillStyle = `rgba(255,222,140,${pulse * 0.45})`;
        ctx.beginPath();
        ctx.moveTo(0, -sr);
        ctx.lineTo(sr * 0.32, -sr * 0.32);
        ctx.lineTo(sr, 0);
        ctx.lineTo(sr * 0.32, sr * 0.32);
        ctx.lineTo(0, sr);
        ctx.lineTo(-sr * 0.32, sr * 0.32);
        ctx.lineTo(-sr, 0);
        ctx.lineTo(-sr * 0.32, -sr * 0.32);
        ctx.closePath();
        ctx.fill();
        ctx.restore();
      }
      return;
    }

    if (skinId === 'mystery_galaxy') {
      grad = ctx.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#040619');
      grad.addColorStop(0.55, '#0F0E3B');
      grad.addColorStop(1, '#1D0F4A');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      // Soft nebula glows
      const n1 = ctx.createRadialGradient(w * 0.22, h * 0.3, 10, w * 0.22, h * 0.3, w * 0.55);
      n1.addColorStop(0, 'rgba(139,92,246,0.22)');
      n1.addColorStop(1, 'rgba(139,92,246,0)');
      ctx.fillStyle = n1;
      ctx.fillRect(0, 0, w, h);

      const n2 = ctx.createRadialGradient(w * 0.8, h * 0.72, 10, w * 0.8, h * 0.72, w * 0.55);
      n2.addColorStop(0, 'rgba(34,211,238,0.16)');
      n2.addColorStop(1, 'rgba(34,211,238,0)');
      ctx.fillStyle = n2;
      ctx.fillRect(0, 0, w, h);

      // Twinkling starfield
      for (let i = 0; i < 42; i++) {
        const sx = ((i * 61.7 + t * (1 + (i % 3) * 0.6)) % w + w) % w;
        const sy = ((i * 97.3) % h);
        const tw = 0.3 + 0.7 * (0.5 + 0.5 * Math.sin(t * (1.2 + (i % 4) * 0.5) + i * 2.3));
        const r = i % 7 === 0 ? 2.1 : 1.2;
        ctx.fillStyle = `rgba(255,255,255,${tw * 0.8})`;
        ctx.beginPath();
        ctx.arc(sx, sy, r, 0, Math.PI * 2);
        ctx.fill();
      }
      return;
    }

    if (skinId === 'rush_arcade') {
      grad = ctx.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#0D0624');
      grad.addColorStop(0.54, '#2B0D4B');
      grad.addColorStop(0.72, '#5E165E');
      grad.addColorStop(1, '#120526');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      // Retro sunset sun disk
      const sunY = h * 0.56;
      const sunR = Math.min(w, h) * 0.24;
      const sunGrad = ctx.createLinearGradient(0, sunY - sunR, 0, sunY + sunR);
      sunGrad.addColorStop(0, '#FFE066');
      sunGrad.addColorStop(0.55, '#FF6B6B');
      sunGrad.addColorStop(1, '#C026D3');
      ctx.save();
      ctx.globalAlpha = 0.35;
      ctx.fillStyle = sunGrad;
      ctx.beginPath();
      ctx.arc(w * 0.5, sunY, sunR, Math.PI, 0, false);
      ctx.closePath();
      ctx.fill();
      ctx.restore();

      // Synthwave perspective grid floor
      ctx.save();
      const horizonY = h * 0.62;
      ctx.strokeStyle = 'rgba(244,114,182,0.22)';
      ctx.lineWidth = 1.2;
      for (let i = -7; i <= 7; i++) {
        ctx.beginPath();
        ctx.moveTo(w * 0.5 + i * (w * 0.045), horizonY);
        ctx.lineTo(w * 0.5 + i * (w * 0.22), h);
        ctx.stroke();
      }
      const scroll = (t * 0.45) % 1;
      for (let j = 0; j < 7; j++) {
        const p = (j + scroll) / 7;
        const gy = horizonY + p * p * (h - horizonY);
        ctx.beginPath();
        ctx.moveTo(0, gy);
        ctx.lineTo(w, gy);
        ctx.stroke();
      }
      ctx.restore();
      return;
    }

    if (skinId === 'rush_gold') {
      grad = ctx.createRadialGradient(w * 0.5, h * 0.32, 15, w * 0.5, h * 0.55, Math.max(w, h) * 0.85);
      grad.addColorStop(0, '#44300B');
      grad.addColorStop(0.55, '#211706');
      grad.addColorStop(1, '#0F0A02');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, w, h);

      // Drifting golden shimmer particles
      for (let i = 0; i < 22; i++) {
        const gx = ((i * 79.3 + Math.sin(t * 0.6 + i) * 16) % w + w) % w;
        const gy = ((i * 47.9 - t * (10 + (i % 4) * 5)) % h + h) % h;
        const alpha = 0.2 + 0.55 * (0.5 + 0.5 * Math.sin(t * 2 + i));
        ctx.fillStyle = `rgba(255,214,70,${alpha * 0.55})`;
        ctx.beginPath();
        ctx.arc(gx, gy, 1.5 + (i % 3), 0, Math.PI * 2);
        ctx.fill();
      }
      return;
    }

    // Default: Classic Glossy Marbles (deep rich blue)
    grad = ctx.createRadialGradient(w * 0.5, h * 0.25, 20, w * 0.5, h * 0.55, Math.max(w, h) * 0.85);
    grad.addColorStop(0, '#1B3B7A');
    grad.addColorStop(0.5, '#10214A');
    grad.addColorStop(1, '#09112A');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);

    // Slow soft glowing accents
    const b1 = ctx.createRadialGradient(w * 0.18, h * 0.22, 0, w * 0.18, h * 0.22, w * 0.45);
    b1.addColorStop(0, 'rgba(56,189,248,0.14)');
    b1.addColorStop(1, 'rgba(56,189,248,0)');
    ctx.fillStyle = b1;
    ctx.fillRect(0, 0, w, h);

    const b2 = ctx.createRadialGradient(w * 0.84, h * 0.78, 0, w * 0.84, h * 0.78, w * 0.48);
    b2.addColorStop(0, 'rgba(124,92,255,0.14)');
    b2.addColorStop(1, 'rgba(124,92,255,0)');
    ctx.fillStyle = b2;
    ctx.fillRect(0, 0, w, h);
  }

  // Draw a single item (marble, candy, gem, planet orb, plasma sphere, coin ball, or mystery "?")
  function drawItem(ctx, cx, cy, r, colorId, skinId, options) {
    const opts = options || {};
    const hidden = !!opts.hidden;
    const scaleX = opts.scaleX !== undefined ? opts.scaleX : 1;
    const scaleY = opts.scaleY !== undefined ? opts.scaleY : 1;
    const colorBlind = !!opts.colorBlind;
    const time = opts.time || 0;

    ctx.save();
    ctx.translate(cx, cy);
    ctx.scale(scaleX, scaleY);

    if (hidden) {
      // Dark mystery orb with crisp "?"
      const g = ctx.createRadialGradient(-r * 0.3, -r * 0.35, r * 0.1, 0, 0, r);
      if (skinId === 'mystery_galaxy') {
        g.addColorStop(0, '#4C4F82');
        g.addColorStop(0.6, '#23244A');
        g.addColorStop(1, '#101028');
      } else {
        g.addColorStop(0, '#5A3F7A');
        g.addColorStop(0.6, '#2B1B42');
        g.addColorStop(1, '#140B21');
      }
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.96, 0, Math.PI * 2);
      ctx.fill();

      ctx.strokeStyle = 'rgba(255,255,255,0.22)';
      ctx.lineWidth = Math.max(1.2, r * 0.08);
      ctx.stroke();

      // Subtle glossy spot
      ctx.fillStyle = 'rgba(255,255,255,0.16)';
      ctx.beginPath();
      ctx.ellipse(-r * 0.28, -r * 0.32, r * 0.24, r * 0.13, -0.6, 0, Math.PI * 2);
      ctx.fill();

      // "?" symbol
      ctx.fillStyle = '#E9D5FF';
      ctx.font = `900 ${Math.round(r * 1.12)}px system-ui, -apple-system, sans-serif`;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('?', 0, r * 0.06);
      ctx.restore();
      return;
    }

    const col = CONFIG.ITEM_COLORS[colorId] || CONFIG.ITEM_COLORS[0];

    if (skinId === 'mystery_gems') {
      // Faceted gemstone with unique shape per color
      ctx.save();
      ctx.shadowColor = hexToRgba(col.hex, 0.48);
      ctx.shadowBlur = r * 0.45;
      traceGemShape(ctx, r * 0.95, col.gem);
      const grad = ctx.createLinearGradient(-r, -r, r, r);
      grad.addColorStop(0, col.light);
      grad.addColorStop(0.46, col.hex);
      grad.addColorStop(1, col.dark);
      ctx.fillStyle = grad;
      ctx.fill();
      ctx.restore();

      traceGemShape(ctx, r * 0.95, col.gem);
      ctx.strokeStyle = 'rgba(255,255,255,0.52)';
      ctx.lineWidth = Math.max(1.2, r * 0.075);
      ctx.stroke();

      // Inner crown facet table
      traceGemShape(ctx, r * 0.52, col.gem);
      ctx.fillStyle = 'rgba(255,255,255,0.24)';
      ctx.fill();
      ctx.strokeStyle = 'rgba(255,255,255,0.4)';
      ctx.lineWidth = Math.max(0.8, r * 0.045);
      ctx.stroke();

      // Sharp sparkle glint
      ctx.fillStyle = 'rgba(255,255,255,0.88)';
      ctx.beginPath();
      ctx.arc(-r * 0.25, -r * 0.32, r * 0.12, 0, Math.PI * 2);
      ctx.fill();

      if (colorBlind) {
        drawColorSymbol(ctx, 0, r * 0.04, r * 0.85, col.symbol, needsLightSymbol(col.hex));
      }
      ctx.restore();
      return;
    }

    if (skinId === 'mystery_galaxy') {
      // Back half of Saturn ring for ringed planets
      if (col.ring) {
        ctx.save();
        ctx.rotate(-0.32);
        ctx.strokeStyle = hexToRgba(col.light, 0.72);
        ctx.lineWidth = Math.max(2, r * 0.17);
        ctx.beginPath();
        ctx.ellipse(0, 0, r * 1.18, r * 0.34, 0, Math.PI, Math.PI * 2);
        ctx.stroke();
        ctx.restore();
      }

      // Glowing planet orb
      ctx.save();
      ctx.shadowColor = hexToRgba(col.hex, 0.65);
      ctx.shadowBlur = r * 0.55;
      const g = ctx.createRadialGradient(-r * 0.32, -r * 0.32, r * 0.08, 0, 0, r * 0.92);
      g.addColorStop(0, '#FFFFFF');
      g.addColorStop(0.18, col.light);
      g.addColorStop(0.62, col.hex);
      g.addColorStop(1, col.dark);
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.9, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      // Subtle atmosphere bands
      ctx.save();
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.9, 0, Math.PI * 2);
      ctx.clip();
      ctx.fillStyle = 'rgba(255,255,255,0.14)';
      ctx.beginPath();
      ctx.ellipse(0, -r * 0.12, r * 1.05, r * 0.22, -0.25, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = 'rgba(0,0,0,0.14)';
      ctx.beginPath();
      ctx.ellipse(0, r * 0.35, r * 1.05, r * 0.2, -0.25, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      // Front half of ring
      if (col.ring) {
        ctx.save();
        ctx.rotate(-0.32);
        ctx.strokeStyle = hexToRgba(col.light, 0.92);
        ctx.lineWidth = Math.max(2, r * 0.17);
        ctx.beginPath();
        ctx.ellipse(0, 0, r * 1.18, r * 0.34, 0, 0, Math.PI);
        ctx.stroke();
        ctx.restore();
      }

      if (colorBlind) {
        drawColorSymbol(ctx, 0, 0, r * 0.88, col.symbol, needsLightSymbol(col.hex));
      }
      ctx.restore();
      return;
    }

    if (skinId === 'classic_candy') {
      // Swirl candy sphere
      const g = ctx.createRadialGradient(-r * 0.3, -r * 0.34, r * 0.08, 0, 0, r);
      g.addColorStop(0, col.light);
      g.addColorStop(0.68, col.hex);
      g.addColorStop(1, col.dark);
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.95, 0, Math.PI * 2);
      ctx.fill();

      // Diagonal swirl stripes clipped to candy
      ctx.save();
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.95, 0, Math.PI * 2);
      ctx.clip();
      ctx.rotate(-0.55);
      ctx.fillStyle = 'rgba(255,255,255,0.28)';
      ctx.fillRect(-r * 1.2, -r * 0.56, r * 2.4, r * 0.24);
      ctx.fillRect(-r * 1.2, r * 0.16, r * 2.4, r * 0.24);
      ctx.restore();

      // Glossy sugar highlight
      ctx.fillStyle = 'rgba(255,255,255,0.75)';
      ctx.beginPath();
      ctx.ellipse(-r * 0.28, -r * 0.34, r * 0.28, r * 0.15, -0.58, 0, Math.PI * 2);
      ctx.fill();

      if (colorBlind) {
        drawColorSymbol(ctx, 0, r * 0.06, r * 0.88, col.symbol, needsLightSymbol(col.hex));
      }
      ctx.restore();
      return;
    }

    if (skinId === 'rush_gold') {
      // Coin-style ball: beveled gold rim + colored enamel center
      const rim = ctx.createLinearGradient(-r, -r, r, r);
      rim.addColorStop(0, '#FFF5B8');
      rim.addColorStop(0.35, '#FFD60A');
      rim.addColorStop(0.7, '#C27800');
      rim.addColorStop(1, '#FFE680');
      ctx.fillStyle = rim;
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.96, 0, Math.PI * 2);
      ctx.fill();

      ctx.strokeStyle = 'rgba(84,48,0,0.45)';
      ctx.lineWidth = Math.max(1, r * 0.06);
      ctx.stroke();

      // Colored enamel center
      const core = ctx.createRadialGradient(-r * 0.22, -r * 0.24, r * 0.06, 0, 0, r * 0.74);
      core.addColorStop(0, col.light);
      core.addColorStop(0.65, col.hex);
      core.addColorStop(1, col.dark);
      ctx.fillStyle = core;
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.72, 0, Math.PI * 2);
      ctx.fill();

      // Inner coin bevel highlight
      ctx.fillStyle = 'rgba(255,255,255,0.58)';
      ctx.beginPath();
      ctx.ellipse(-r * 0.22, -r * 0.26, r * 0.24, r * 0.12, -0.55, 0, Math.PI * 2);
      ctx.fill();

      if (colorBlind) {
        drawColorSymbol(ctx, 0, r * 0.02, r * 0.78, col.symbol, needsLightSymbol(col.hex));
      }
      ctx.restore();
      return;
    }

    if (skinId === 'rush_arcade') {
      // Glowing arcade neon sphere
      ctx.save();
      ctx.shadowColor = col.hex;
      ctx.shadowBlur = r * 0.6;
      const g = ctx.createRadialGradient(-r * 0.25, -r * 0.28, r * 0.06, 0, 0, r * 0.94);
      g.addColorStop(0, '#FFFFFF');
      g.addColorStop(0.24, col.light);
      g.addColorStop(0.7, col.hex);
      g.addColorStop(1, col.dark);
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.93, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      ctx.strokeStyle = 'rgba(255,255,255,0.45)';
      ctx.lineWidth = Math.max(1, r * 0.06);
      ctx.beginPath();
      ctx.arc(0, 0, r * 0.92, 0, Math.PI * 2);
      ctx.stroke();

      if (colorBlind) {
        drawColorSymbol(ctx, 0, r * 0.02, r * 0.88, col.symbol, needsLightSymbol(col.hex));
      }
      ctx.restore();
      return;
    }

    // Default: Glossy 3D Marble
    const g = ctx.createRadialGradient(-r * 0.3, -r * 0.34, r * 0.05, 0, 0, r * 0.98);
    g.addColorStop(0, '#FFFFFF');
    g.addColorStop(0.18, col.light);
    g.addColorStop(0.64, col.hex);
    g.addColorStop(1, col.dark);
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.arc(0, 0, r * 0.95, 0, Math.PI * 2);
    ctx.fill();

    // Subtle bottom bounce light
    ctx.fillStyle = hexToRgba(col.light, 0.28);
    ctx.beginPath();
    ctx.ellipse(r * 0.14, r * 0.56, r * 0.34, r * 0.14, -0.35, 0, Math.PI * 2);
    ctx.fill();

    // Primary specular oval
    ctx.fillStyle = 'rgba(255,255,255,0.78)';
    ctx.beginPath();
    ctx.ellipse(-r * 0.28, -r * 0.34, r * 0.27, r * 0.14, -0.62, 0, Math.PI * 2);
    ctx.fill();

    // Crisp rim
    ctx.strokeStyle = 'rgba(255,255,255,0.18)';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.arc(0, 0, r * 0.95, 0, Math.PI * 2);
    ctx.stroke();

    if (colorBlind) {
      drawColorSymbol(ctx, 0, r * 0.05, r * 0.88, col.symbol, needsLightSymbol(col.hex));
    }

    void time;
    ctx.restore();
  }

  // Draw liquid layers inside a bottle/glass (for Water Sort)
  function drawLiquidLayers(ctx, x, y, w, h, cap, layers, skinId, options) {
    if (!layers || layers.length === 0) return;
    const opts = options || {};
    const time = opts.time || 0;
    const wobble = opts.wobble || 0;
    const colorBlind = !!opts.colorBlind;
    const topFillOverride = opts.topFillOverride; // optional fractional layer height during pour

    const innerBottom = y + h - 3;
    const innerHeight = h - Math.max(18, h * 0.14);
    const layerH = innerHeight / cap;

    ctx.save();
    tubeShapePath(ctx, x + 2, y + 2, w - 4, h - 4, skinId);
    ctx.clip();

    for (let i = 0; i < layers.length; i++) {
      const colorId = layers[i];
      const col = CONFIG.ITEM_COLORS[colorId] || CONFIG.ITEM_COLORS[0];
      const isTop = i === layers.length - 1;
      const frac = isTop && topFillOverride !== undefined ? topFillOverride : 1;
      const segTop = innerBottom - (i + frac) * layerH;
      const segBottom = innerBottom - i * layerH + 1.5;

      // Liquid body gradient
      const lg = ctx.createLinearGradient(x, segTop, x + w, segTop);
      if (skinId === 'water_neon') {
        lg.addColorStop(0, col.light);
        lg.addColorStop(0.28, col.hex);
        lg.addColorStop(0.76, col.hex);
        lg.addColorStop(1, col.dark);
      } else {
        lg.addColorStop(0, col.light);
        lg.addColorStop(0.35, col.hex);
        lg.addColorStop(1, col.dark);
      }
      ctx.fillStyle = lg;

      if (isTop) {
        // Wavy liquid surface
        const amp = Math.min(6, 1.4 + wobble * 5.2);
        const phase = time * 6.5 + i;
        ctx.beginPath();
        ctx.moveTo(x, segBottom);
        ctx.lineTo(x, segTop);
        const steps = 12;
        for (let s = 0; s <= steps; s++) {
          const px = x + (w * s) / steps;
          const wave = Math.sin((s / steps) * Math.PI * 2 + phase) * amp;
          ctx.lineTo(px, segTop + wave);
        }
        ctx.lineTo(x + w, segBottom);
        ctx.closePath();
        ctx.fill();

        // Bright meniscus surface rim
        ctx.strokeStyle = skinId === 'water_neon' ? 'rgba(255,255,255,0.75)' : 'rgba(255,255,255,0.58)';
        ctx.lineWidth = skinId === 'water_neon' ? 2.4 : 2;
        ctx.beginPath();
        for (let s = 0; s <= steps; s++) {
          const px = x + (w * s) / steps;
          const wave = Math.sin((s / steps) * Math.PI * 2 + phase) * amp;
          if (s === 0) ctx.moveTo(px, segTop + wave);
          else ctx.lineTo(px, segTop + wave);
        }
        ctx.stroke();
      } else {
        ctx.fillRect(x, segTop, w, segBottom - segTop);
      }

      // Rising bubbles for Neon Lab
      if (skinId === 'water_neon') {
        ctx.fillStyle = 'rgba(255,255,255,0.4)';
        const bCount = 2;
        for (let b = 0; b < bCount; b++) {
          const bx = x + w * (0.28 + b * 0.42 + Math.sin(time * 2 + i + b) * 0.06);
          const prog = (time * 0.65 + i * 0.37 + b * 0.51) % 1;
          const by = segBottom - 2 - prog * Math.max(4, segBottom - segTop - 4);
          ctx.beginPath();
          ctx.arc(bx, by, Math.max(1.4, w * 0.042), 0, Math.PI * 2);
          ctx.fill();
        }
      }

      // Color-blind symbol centered in layer
      if (colorBlind) {
        drawColorSymbol(ctx, x + w / 2, segTop + layerH * frac * 0.5, Math.min(w, layerH) * 0.44, col.symbol, needsLightSymbol(col.hex));
      }
    }

    ctx.restore();
  }

  // Draw the tube/jar/bottle glass container shell, rim, reflections, and complete cap
  function drawContainer(ctx, x, y, w, h, skinId, options) {
    const opts = options || {};
    const selected = !!opts.selected;
    const completed = !!opts.completed;
    const capProgress = opts.capProgress !== undefined ? opts.capProgress : (completed ? 1 : 0);
    const time = opts.time || 0;
    const lightBg = skinId === 'classic_candy' || skinId === 'water_juice';

    ctx.save();

    // Soft drop shadow underneath
    ctx.fillStyle = lightBg ? 'rgba(40,25,60,0.12)' : 'rgba(0,0,0,0.34)';
    ctx.beginPath();
    ctx.ellipse(x + w / 2, y + h + 7, w * 0.44, 6.5, 0, 0, Math.PI * 2);
    ctx.fill();

    // Selected glow halo
    if (selected) {
      ctx.save();
      tubeShapePath(ctx, x, y, w, h, skinId);
      ctx.shadowColor = skinId === 'rush_gold' ? '#FFD60A' : skinId === 'rush_arcade' ? '#F472B6' : '#38BDF8';
      ctx.shadowBlur = 18;
      ctx.strokeStyle = skinId === 'rush_gold' ? 'rgba(255,214,10,0.9)' : 'rgba(255,255,255,0.85)';
      ctx.lineWidth = 3;
      ctx.stroke();
      ctx.restore();
    }

    // Subtle glass inner backdrop (drawn behind items when called before items)
    if (opts.drawBackOnly) {
      tubeShapePath(ctx, x, y, w, h, skinId);
      if (lightBg) {
        ctx.fillStyle = 'rgba(255,255,255,0.52)';
      } else if (skinId === 'rush_arcade') {
        ctx.fillStyle = 'rgba(22,12,48,0.62)';
      } else if (skinId === 'rush_gold') {
        ctx.fillStyle = 'rgba(34,24,8,0.62)';
      } else {
        ctx.fillStyle = 'rgba(255,255,255,0.065)';
      }
      ctx.fill();
      ctx.restore();
      return;
    }

    // Glass body sheen
    tubeShapePath(ctx, x, y, w, h, skinId);
    const sheen = ctx.createLinearGradient(x, y, x + w, y);
    if (lightBg) {
      sheen.addColorStop(0, 'rgba(255,255,255,0.52)');
      sheen.addColorStop(0.24, 'rgba(255,255,255,0.12)');
      sheen.addColorStop(0.8, 'rgba(255,255,255,0.05)');
      sheen.addColorStop(1, 'rgba(255,255,255,0.38)');
    } else {
      sheen.addColorStop(0, 'rgba(255,255,255,0.2)');
      sheen.addColorStop(0.22, 'rgba(255,255,255,0.04)');
      sheen.addColorStop(0.78, 'rgba(255,255,255,0.02)');
      sheen.addColorStop(1, 'rgba(255,255,255,0.16)');
    }
    ctx.fillStyle = sheen;
    ctx.fill();

    // Diagonal shine sweep micro-animation
    ctx.save();
    tubeShapePath(ctx, x, y, w, h, skinId);
    ctx.clip();
    const sweepPhase = (time * 0.28 + x * 0.004) % 1;
    if (sweepPhase < 0.25) {
      const sp = sweepPhase / 0.25;
      const sx = x - w + sp * (w * 3);
      ctx.fillStyle = lightBg ? 'rgba(255,255,255,0.28)' : 'rgba(255,255,255,0.11)';
      ctx.beginPath();
      ctx.moveTo(sx, y);
      ctx.lineTo(sx + w * 0.28, y);
      ctx.lineTo(sx - w * 0.1, y + h);
      ctx.lineTo(sx - w * 0.38, y + h);
      ctx.closePath();
      ctx.fill();
    }
    ctx.restore();

    // Lab tick marks for Neon Lab
    if (skinId === 'water_neon') {
      ctx.strokeStyle = 'rgba(34,211,238,0.38)';
      ctx.lineWidth = 1.4;
      for (let i = 1; i <= 3; i++) {
        const ty = y + h - 3 - ((h - Math.max(18, h * 0.14)) * i) / 4;
        ctx.beginPath();
        ctx.moveTo(x + w - 9, ty);
        ctx.lineTo(x + w - 2, ty);
        ctx.stroke();
      }
    }

    // Crisp outer glass outline
    tubeShapePath(ctx, x, y, w, h, skinId);
    if (skinId === 'rush_arcade') {
      ctx.strokeStyle = selected ? '#FFE066' : 'rgba(244,114,182,0.86)';
      ctx.lineWidth = selected ? 3 : 2.3;
    } else if (skinId === 'rush_gold') {
      ctx.strokeStyle = selected ? '#FFF08A' : 'rgba(255,200,61,0.88)';
      ctx.lineWidth = selected ? 3 : 2.4;
    } else if (skinId === 'water_neon') {
      ctx.strokeStyle = selected ? '#FFFFFF' : 'rgba(34,211,238,0.68)';
      ctx.lineWidth = selected ? 2.8 : 2.1;
    } else if (skinId === 'mystery_gems') {
      ctx.strokeStyle = selected ? '#F5D0FE' : 'rgba(232,193,112,0.72)';
      ctx.lineWidth = selected ? 2.8 : 2.1;
    } else if (skinId === 'mystery_galaxy') {
      ctx.strokeStyle = selected ? '#FFFFFF' : 'rgba(165,180,252,0.64)';
      ctx.lineWidth = selected ? 2.8 : 2.0;
    } else if (lightBg) {
      ctx.strokeStyle = selected ? '#EC4899' : 'rgba(100,80,120,0.28)';
      ctx.lineWidth = selected ? 3 : 2.2;
    } else {
      ctx.strokeStyle = selected ? '#FFFFFF' : 'rgba(255,255,255,0.52)';
      ctx.lineWidth = selected ? 2.8 : 2.1;
    }
    ctx.stroke();

    // Left vertical specular reflection strip
    ctx.fillStyle = lightBg ? 'rgba(255,255,255,0.68)' : 'rgba(255,255,255,0.24)';
    roundRectPath(ctx, x + w * 0.14, y + h * 0.1, Math.max(2.5, w * 0.09), h * 0.62, 4);
    ctx.fill();

    // Top rim lip
    const rimH = Math.max(6, Math.min(10, w * 0.17));
    const rimPad = skinId === 'classic_candy' ? 2 : 4;
    const rimGrad = ctx.createLinearGradient(x - rimPad, y, x + w + rimPad, y);
    if (skinId === 'rush_gold') {
      rimGrad.addColorStop(0, '#C27800');
      rimGrad.addColorStop(0.5, '#FFF3B0');
      rimGrad.addColorStop(1, '#B56B00');
    } else if (skinId === 'rush_arcade') {
      rimGrad.addColorStop(0, '#C026D3');
      rimGrad.addColorStop(0.5, '#F9A8D4');
      rimGrad.addColorStop(1, '#22D3EE');
    } else if (skinId === 'water_neon') {
      rimGrad.addColorStop(0, '#0891B2');
      rimGrad.addColorStop(0.5, '#CFFAFE');
      rimGrad.addColorStop(1, '#0891B2');
    } else if (skinId === 'mystery_gems') {
      rimGrad.addColorStop(0, '#9A6B26');
      rimGrad.addColorStop(0.5, '#FDE68A');
      rimGrad.addColorStop(1, '#9A6B26');
    } else if (skinId === 'classic_candy') {
      rimGrad.addColorStop(0, '#F472B6');
      rimGrad.addColorStop(0.5, '#FCE7F3');
      rimGrad.addColorStop(1, '#2DD4BF');
    } else if (skinId === 'water_juice') {
      rimGrad.addColorStop(0, 'rgba(255,255,255,0.65)');
      rimGrad.addColorStop(0.5, '#FFFFFF');
      rimGrad.addColorStop(1, 'rgba(255,255,255,0.65)');
    } else {
      rimGrad.addColorStop(0, 'rgba(200,225,255,0.58)');
      rimGrad.addColorStop(0.5, 'rgba(255,255,255,0.92)');
      rimGrad.addColorStop(1, 'rgba(200,225,255,0.52)');
    }
    ctx.fillStyle = rimGrad;
    roundRectPath(ctx, x - rimPad, y - rimH * 0.45, w + rimPad * 2, rimH, rimH * 0.5);
    ctx.fill();

    // Closing cork/crown cap when tube is complete!
    if (completed && capProgress > 0) {
      const p = Math.min(1, capProgress);
      const dropY = (1 - p) * -28;
      const capW = w * 0.86;
      const capH = Math.max(10, rimH * 1.45);
      const capX = x + (w - capW) / 2;
      const capY = y - rimH * 0.45 - capH + 3 + dropY;

      ctx.save();
      ctx.globalAlpha = Math.min(1, p * 1.5);
      const cg = ctx.createLinearGradient(capX, capY, capX + capW, capY + capH);
      cg.addColorStop(0, '#FFE066');
      cg.addColorStop(0.5, '#FFC83D');
      cg.addColorStop(1, '#D97706');
      ctx.fillStyle = cg;
      roundRectPath(ctx, capX, capY, capW, capH, 5);
      ctx.fill();
      ctx.strokeStyle = '#7C3E00';
      ctx.lineWidth = 1.5;
      ctx.stroke();

      // Tiny checkmark dot / gleam on cap
      ctx.fillStyle = 'rgba(255,255,255,0.65)';
      roundRectPath(ctx, capX + 5, capY + 2, capW * 0.45, 3, 2);
      ctx.fill();
      ctx.restore();
    }

    ctx.restore();
  }

  // Compute responsive tube layout for 1 row (<=6) or 2 rows (>6)
  function computeLayout(tubeCount, width, height, cap) {
    const padX = Math.max(14, width * 0.045);
    const padTop = Math.max(58, height * 0.14); // space for lifted ball / pouring bottle / hint arrow
    const padBottom = Math.max(22, height * 0.055);
    const rows = tubeCount > 6 ? 2 : 1;
    const topRowCount = rows === 2 ? Math.ceil(tubeCount / 2) : tubeCount;
    const botRowCount = rows === 2 ? tubeCount - topRowCount : 0;
    const maxCols = Math.max(topRowCount, botRowCount);

    const availW = Math.max(200, width - padX * 2);
    const availH = Math.max(180, height - padTop - padBottom);
    const rowGap = rows === 2 ? Math.max(54, Math.min(76, availH * 0.17)) : 0;
    const maxTubeH = (availH - rowGap) / rows;

    const gapRatio = 0.24;
    let tubeW = availW / (maxCols + (maxCols - 1) * gapRatio);
    tubeW = Math.min(tubeW, 74, maxTubeH * 0.34);
    tubeW = Math.max(34, tubeW);

    let tubeH = Math.min(maxTubeH, tubeW * (cap * 0.8 + 0.56));
    const itemR = Math.min(tubeW * 0.42, (tubeH - 18) / (cap * 2.08));
    tubeH = Math.max(itemR * 2.08 * cap + 18, Math.min(tubeH, itemR * 2.25 * cap + 26));

    const gapX = Math.min(
      Math.max(8, tubeW * 0.32),
      maxCols > 1 ? Math.max(6, (availW - maxCols * tubeW) / (maxCols - 1)) : 0
    );

    const totalContentH = rows === 2 ? tubeH * 2 + rowGap : tubeH;
    const startY = padTop + Math.max(0, (availH - totalContentH) / 2);

    const rects = [];
    for (let r = 0; r < rows; r++) {
      const count = r === 0 ? topRowCount : botRowCount;
      const rowW = count * tubeW + Math.max(0, count - 1) * gapX;
      const startX = (width - rowW) / 2;
      const y = startY + r * (tubeH + rowGap);
      for (let c = 0; c < count; c++) {
        rects.push({
          x: startX + c * (tubeW + gapX),
          y,
          w: tubeW,
          h: tubeH,
          itemR,
        });
      }
    }

    return { rects, tubeW, tubeH, itemR, rows };
  }

  function getItemSlotPos(rect, slotIndex, cap) {
    const step = (rect.h - 14) / cap;
    const cy = rect.y + rect.h - 8 - step * (slotIndex + 0.5);
    return { x: rect.x + rect.w / 2, y: cy };
  }

  // Curved pulsing hint arrow from source tube to target tube
  function drawHintArrow(ctx, fromRect, toRect, time) {
    const pulse = 0.72 + 0.28 * Math.sin(time * 7);
    const sx = fromRect.x + fromRect.w / 2;
    const sy = fromRect.y - 16;
    const ex = toRect.x + toRect.w / 2;
    const ey = toRect.y - 16;
    const midX = (sx + ex) / 2;
    const arcLift = Math.min(82, Math.max(38, Math.hypot(ex - sx, ey - sy) * 0.28));
    const midY = Math.min(sy, ey) - arcLift;

    ctx.save();
    ctx.globalAlpha = pulse;
    ctx.strokeStyle = '#FFD60A';
    ctx.shadowColor = '#FF8A00';
    ctx.shadowBlur = 12;
    ctx.lineWidth = 4.5;
    ctx.lineCap = 'round';
    ctx.setLineDash([8, 6]);
    ctx.lineDashOffset = -time * 40;
    ctx.beginPath();
    ctx.moveTo(sx, sy);
    ctx.quadraticCurveTo(midX, midY, ex, ey);
    ctx.stroke();

    // Solid arrowhead at destination
    ctx.setLineDash([]);
    const ang = Math.atan2(ey - midY, ex - midX);
    ctx.translate(ex, ey);
    ctx.rotate(ang);
    ctx.fillStyle = '#FFD60A';
    ctx.beginPath();
    ctx.moveTo(6, 0);
    ctx.lineTo(-10, -8);
    ctx.lineTo(-10, 8);
    ctx.closePath();
    ctx.fill();
    ctx.restore();

    // Source/Target glow rings
    [fromRect, toRect].forEach((r, idx) => {
      ctx.save();
      ctx.globalAlpha = pulse * 0.85;
      ctx.strokeStyle = idx === 0 ? '#FFD60A' : '#2EE59D';
      ctx.lineWidth = 3;
      tubeShapePath(ctx, r.x - 4, r.y - 4, r.w + 8, r.h + 8, 'classic_marbles');
      ctx.stroke();
      ctx.restore();
    });
  }

  /**
   * Reusable live animated mini-preview canvas renderer for Home mode cards and Skin Picker cards.
   */
  function renderPreview(canvas, modeId, skinId, time) {
    if (!canvas) return;
    const dpr = Math.min(2, root.devicePixelRatio || 1);
    const rect = canvas.getBoundingClientRect();
    const w = Math.max(80, Math.floor(rect.width));
    const h = Math.max(60, Math.floor(rect.height));
    if (canvas.width !== Math.floor(w * dpr) || canvas.height !== Math.floor(h * dpr)) {
      canvas.width = Math.floor(w * dpr);
      canvas.height = Math.floor(h * dpr);
    }
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    drawBackground(ctx, w, h, skinId, time);

    const mode = CONFIG.getMode(modeId);
    const sampleTubes = [
      [0, 6, 2, 0],
      [2, 4, 6, 2],
      [6, 0, 4, 4],
    ];
    const tCount = sampleTubes.length;
    const tubeH = Math.min(h * 0.7, 94);
    const tubeW = Math.min(tubeH * 0.35, w / 4.2);
    const gap = Math.max(10, tubeW * 0.42);
    const totalW = tCount * tubeW + (tCount - 1) * gap;
    const startX = (w - totalW) / 2;
    const startY = (h - tubeH) / 2 + h * 0.08;
    const itemR = Math.min(tubeW * 0.42, (tubeH - 14) / 8.5);
    const colorBlind = CSM.Storage.get().settings.colorBlind;

    for (let i = 0; i < tCount; i++) {
      const tx = startX + i * (tubeW + gap);
      const bob = i === 1 ? Math.sin(time * 3.1) * 4 : 0;
      const ty = startY;
      drawContainer(ctx, tx, ty, tubeW, tubeH, skinId, { drawBackOnly: true, time });

      if (mode.pourMode) {
        drawLiquidLayers(ctx, tx, ty, tubeW, tubeH, 4, sampleTubes[i], skinId, {
          time,
          wobble: 0.25 + 0.15 * Math.sin(time * 2.5 + i),
          colorBlind,
        });
      } else {
        for (let s = 0; s < sampleTubes[i].length; s++) {
          const isHidden = mode.mystery && s < 3;
          const isLifted = i === 1 && s === 3;
          const pos = getItemSlotPos({ x: tx, y: ty, w: tubeW, h: tubeH, itemR }, s, 4);
          drawItem(
            ctx,
            pos.x,
            isLifted ? ty - itemR * 0.95 + bob : pos.y,
            itemR,
            sampleTubes[i][s],
            skinId,
            { hidden: isHidden, colorBlind, time }
          );
        }
      }

      drawContainer(ctx, tx, ty, tubeW, tubeH, skinId, {
        selected: i === 1 && !mode.pourMode,
        completed: false,
        time,
      });
    }
  }

  CSM.Renderer = {
    roundRectPath,
    tubeShapePath,
    hexToRgba,
    drawBackground,
    drawItem,
    drawLiquidLayers,
    drawContainer,
    computeLayout,
    getItemSlotPos,
    drawHintArrow,
    renderPreview,
  };
})(window);
