(function() {
  if (window.__b40Sniff) return;
  const mp4Map = new Map();
  const globalRecentMp4 = [];

  function isMp4(u) {
    if (!u || typeof u !== "string" || !u.startsWith("http")) return false;
    const l = u.toLowerCase();
    if (l.includes(".m4s") || l.includes(".m3u8") || l.includes(".ts") || l.includes(".mpd") || l.includes("init.mp4") || l.includes("mp4a") || l.includes("byterange")) return false;
    return l.includes(".mp4") || l.includes(".webm");
  }
  function isVideoThumb(u) {
    if (!u || typeof u !== "string") return false;
    const l = u.toLowerCase();
    return l.includes("video_thumb") || l.includes("amplify_video") || l.includes("tweet_video") || l.includes("card_img");
  }
  function extractMediaIdFromPoster(u) {
    if (!u || typeof u !== "string") return "";
    const m = u.match(/(?:ext_tw_video_thumb|amplify_video_thumb|tweet_video_thumb|amplify_video|ext_tw_video)\/(\d{10,22})/);
    return m ? m[1] : "";
  }
  function score(u) {
    const m = u.match(/\/(\d+)x(\d+)\//);
    return m ? parseInt(m[1], 10) * parseInt(m[2], 10) : 100000;
  }
  function top3(urls) {
    const out = [], seen = new Set();
    [...urls].filter(isMp4).sort((a, b) => score(b) - score(a)).forEach(u => {
      const c = u.replace(/\\\//g, "/").trim(), b = c.split("?")[0];
      if (!seen.has(b)) { seen.add(b); out.push(c); }
    });
    if (out.length === 0) return [];
    if (out.length === 1) return [out[0]];
    if (out.length === 2) return [out[0], out[1]];
    return [out[0], out[Math.floor(out.length / 2)], out[out.length - 1]];
  }
  function recordUrl(u) {
    if (!isMp4(u)) return;
    const clean = u.replace(/\\\//g, "/").trim();
    if (!globalRecentMp4.includes(clean)) {
      globalRecentMp4.unshift(clean);
      if (globalRecentMp4.length > 40) globalRecentMp4.pop();
    }
    const mid = extractMediaIdFromPoster(clean);
    if (mid) {
      if (!mp4Map.has(mid)) mp4Map.set(mid, new Set());
      mp4Map.get(mid).add(clean);
    }
  }

  // Passive PerformanceObserver catches Ads/Amplify/Video Card MP4 streams with ZERO fetch/XHR hooking!
  try {
    if (typeof PerformanceObserver !== "undefined") {
      new PerformanceObserver(list => {
        list.getEntries().forEach(e => { if (e && e.name && isMp4(e.name)) recordUrl(e.name); });
      }).observe({ entryTypes: ["resource"] });
    }
  } catch (e) {}

  function extractMp4StringsFromText(str, dest) {
    if (!str || typeof str !== "string") return;
    if (!str.includes("video.twimg.com") && !str.includes(".mp4")) return;
    const matches = str.match(/https?:\\?\/\\?\/video\.twimg\.com[^"'\s\\<>]+\.mp4[^"'\s\\<>]*/gi) || [];
    matches.forEach(u => {
      const clean = u.replace(/\\\//g, "/");
      if (isMp4(clean)) { dest.push(clean); recordUrl(clean); }
    });
  }

  function extractFromScopedFiber(scopeEl) {
    const found = [];
    if (!scopeEl) return found;
    const vis = new WeakSet();
    function walkFiber(obj, dep) {
      if (!obj || typeof obj !== "object" || dep > 18 || vis.has(obj)) return;
      vis.add(obj);
      if (Array.isArray(obj)) {
        for (let i = 0; i < Math.min(obj.length, 35); i++) walkFiber(obj[i], dep + 1);
        return;
      }
      // Direct tweet & Ads/Amplify video_info.variants
      if (obj.video_info && Array.isArray(obj.video_info.variants)) {
        obj.video_info.variants.forEach(v => { if (v && v.url && isMp4(v.url)) { found.push(v.url); recordUrl(v.url); } });
      }
      if (Array.isArray(obj.variants)) {
        obj.variants.forEach(v => { if (v && v.url && isMp4(v.url)) { found.push(v.url); recordUrl(v.url); } });
      }
      // X Ads / Video Website Card / Unified Card stringified JSON payloads!
      if (obj.string_value && typeof obj.string_value === "string") {
        extractMp4StringsFromText(obj.string_value, found);
        if (obj.string_value.trim().startsWith("{") && obj.string_value.includes("media_entities")) {
          try { walkFiber(JSON.parse(obj.string_value), dep + 1); } catch (e) {}
        }
      }
      if (obj.media_entities && typeof obj.media_entities === "object") {
        walkFiber(obj.media_entities, dep + 1);
      }
      if (obj.binding_values && typeof obj.binding_values === "object") {
        walkFiber(obj.binding_values, dep + 1);
      }
      for (const k in obj) {
        if (k === "return" || k === "_owner" || k === "stateNode" || k === "alternate" || k === "sibling") continue;
        try {
          const val = obj[k];
          if (typeof val === "string") {
            if (val.includes("video.twimg.com")) extractMp4StringsFromText(val, found);
          } else if (val && typeof val === "object") {
            walkFiber(val, dep + 1);
          }
        } catch (e) {}
      }
    }
    const nodes = [scopeEl, ...scopeEl.querySelectorAll("video,[data-testid='videoPlayer'],[data-testid='videoComponent'],[data-testid='card.wrapper'],[data-testid='card.layoutLarge.media'],[data-testid='tweetPhoto'],a,div")].slice(0, 65);
    for (const el of nodes) {
      for (const k in el) {
        if (k.startsWith("__reactProps") || k.startsWith("__reactFiber")) walkFiber(el[k], 0);
      }
    }
    return found;
  }

  function collectVideoForArticle(art, vid) {
    const arr = [];
    const scope = art || (vid ? vid.closest("div") : null);
    if (vid && isMp4(vid.currentSrc || vid.src)) arr.push(vid.currentSrc || vid.src);
    if (vid) vid.querySelectorAll("source").forEach(s => { if (isMp4(s.src)) arr.push(s.src); });

    let posterMediaId = vid ? extractMediaIdFromPoster(vid.poster) : "";
    if (!posterMediaId && scope) {
      const thumbImg = scope.querySelector('img[src*="video_thumb"],img[src*="amplify_video"],img[src*="tweet_video"]');
      if (thumbImg) posterMediaId = extractMediaIdFromPoster(thumbImg.src);
    }
    if (posterMediaId && mp4Map.has(posterMediaId)) {
      mp4Map.get(posterMediaId).forEach(u => arr.push(u));
    }
    try {
      performance.getEntriesByType("resource").forEach(e => {
        if (e && isMp4(e.name)) {
          recordUrl(e.name);
          if (!posterMediaId || e.name.includes(posterMediaId)) arr.push(e.name);
        }
      });
    } catch (e) {}

    if (scope) extractFromScopedFiber(scope).forEach(u => arr.push(u));
    // Fallback: if Ads Card video is playing via MSE/resource buffer, surface latest observed video.twimg.com mp4
    if (!arr.length && globalRecentMp4.length) globalRecentMp4.slice(0, 6).forEach(u => arr.push(u));
    return top3(arr);
  }

  function openSheet(items, mediaType) {
    const old = document.getElementById("_b40_dl"); if (old) old.remove();
    const m = document.createElement("div"); m.id = "_b40_dl";
    m.style.cssText = "position:fixed;left:50%;bottom:68px;transform:translateX(-50%);z-index:2147483647;width:312px;background:#160A07;color:#FFF5EB;border:2px solid #F4C95D;border-radius:18px;padding:12px;box-shadow:0 16px 40px rgba(0,0,0,0.96);font-family:system-ui,sans-serif;font-size:11.5px;";
    m.innerHTML = '<div style="display:flex;justify-content:space-between;margin-bottom:8px;"><b style="color:#F4C95D;">📥 Anti V2 Media (' + (mediaType || 'Video / Ads Card') + ')</b><span id="_b40_dx" style="color:#EF4444;font-weight:900;cursor:pointer;padding:2px 6px;">✕</span></div><div id="_b40_db"></div>';
    document.body.appendChild(m);
    document.getElementById("_b40_dx").onclick = () => m.remove();
    const db = document.getElementById("_b40_db");
    if (!items.length) {
      db.innerHTML = "<div style='color:#FDA4AF;'>⚠️ ভিডিও স্ট্রিম এখনো লোড হয়নি — ভিডিওটি ১ সেকেন্ড প্লে করে আবার স্ক্যান চাপো!</div>";
      return;
    }
    const tiers = ["🔥 HIGH HD", "⚡ MEDIUM SD", "📦 LOW SAVER"];
    items.slice(0, 3).forEach((u, i) => {
      const res = (u.match(/\/(\d+x\d+)\//) || [])[1] || "";
      const card = document.createElement("div"); card.style.cssText = "background:#2E1610;border:1px solid #6E3A28;border-radius:12px;padding:8px;margin-bottom:7px;";
      const lbl = document.createElement("div"); lbl.textContent = tiers[i] + (res ? " [" + res + "]" : "") + " • Direct MP4"; lbl.style.cssText = "font-size:11px;font-weight:700;margin-bottom:6px;color:#FFF5EB;";
      const row = document.createElement("div"); row.style.cssText = "display:flex;gap:5px;";
      const bPl = document.createElement("button"); bPl.textContent = "▶ নতুন ট্যাব"; bPl.style.cssText = "background:#F4C95D;color:#1A0B05;border:0;border-radius:7px;padding:6px 9px;font-weight:900;font-size:10.5px;";
      bPl.onclick = () => { if (window.B40Bridge && window.B40Bridge.openInNewTab) window.B40Bridge.openInNewTab(u); else window.open(u, "_blank"); m.remove(); };
      const bCp = document.createElement("button"); bCp.textContent = "📋 লিংক"; bCp.style.cssText = "flex:1;background:#F59E0B;color:#1A0B05;border:0;border-radius:7px;padding:6px;font-weight:900;font-size:10.5px;";
      bCp.onclick = () => { if (window.B40Bridge) window.B40Bridge.copyText("Media URL", u); m.remove(); };
      const bDl = document.createElement("button"); bDl.textContent = "📥 সেভ"; bDl.style.cssText = "flex:1;background:#10B981;color:#FFF;border:0;border-radius:7px;padding:6px;font-weight:900;font-size:10.5px;";
      bDl.onclick = () => { if (window.B40Bridge) window.B40Bridge.downloadUrl(u); m.remove(); };
      row.appendChild(bPl); row.appendChild(bCp); row.appendChild(bDl); card.appendChild(lbl); card.appendChild(row); db.appendChild(card);
    });
  }

  function scanCurrent() {
    const cy = window.innerHeight / 2;
    const arts = [...document.querySelectorAll("article")];
    const art = arts.find(a => { const r = a.getBoundingClientRect(); return r.top <= cy && r.bottom >= cy; }) || arts[0];
    if (!art) { openSheet(top3(globalRecentMp4), "Video"); return; }

    const vid = art.querySelector("video");
    const hasVideoOrCard = vid || art.querySelector('[data-testid="videoPlayer"],[data-testid="videoComponent"],[data-testid="card.wrapper"],[data-testid="card.layoutLarge.media"]');
    if (hasVideoOrCard) {
      const vids = collectVideoForArticle(art, vid);
      if (vids.length) { openSheet(vids, "Video / Ads Card"); return; }
    }
    const im = art.querySelector('img[src*="pbs.twimg.com/media"],img[src*="pbs.twimg.com/card_img"]');
    if (im && im.src) {
      const orig = im.src.replace(/name=[a-z0-9_]+/i, "name=orig");
      openSheet([orig, orig.replace("name=orig", "name=large"), orig.replace("name=orig", "name=small")], "Image / Card");
      return;
    }
    openSheet(top3(globalRecentMp4), "Video");
  }

  document.addEventListener("contextmenu", e => {
    const t = e.target; if (!t || !window.B40Bridge) return;
    if (t.closest && t.closest('[data-testid="tweetText"],input,textarea,[role="textbox"],p,h1,h2,h3')) return;
    if (window.getSelection && String(window.getSelection()).trim().length > 0) return;

    const art = t.closest ? t.closest("article") : null;
    const vBox = t.tagName === "VIDEO" ? t : (t.closest ? t.closest("[data-testid='videoPlayer'],[data-testid='videoComponent'],[data-testid='card.wrapper'],[data-testid='card.layoutLarge.media'],video") : null);
    const isImg = t.tagName === "IMG";
    if (vBox || (isImg && isVideoThumb(t.src))) {
      const vid = vBox ? (vBox.tagName === "VIDEO" ? vBox : vBox.querySelector("video")) : (art ? art.querySelector("video") : null);
      const items = collectVideoForArticle(art, vid);
      if (items.length) { e.preventDefault(); openSheet(items, "Video / Ads Card"); return; }
    }
    if (isImg && t.src && t.src.startsWith("http") && !t.src.includes("emoji")) {
      e.preventDefault();
      const orig = t.src.includes("pbs.twimg.com") ? t.src.replace(/name=[a-z0-9_]+/i, "name=orig") : t.src;
      openSheet(t.src.includes("pbs.twimg.com") ? [orig, orig.replace("name=orig", "name=large")] : [orig], "Image");
    }
  }, true);

  window.__b40Sniff = { openSheet, scanCurrent };
})();
