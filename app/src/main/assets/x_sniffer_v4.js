(function() {
  if (window.__b40Sniff) return;
  function isValidMp4(u) {
    if (!u || typeof u !== "string" || !u.startsWith("http")) return false;
    const l = u.toLowerCase();
    if (l.startsWith("blob:") || l.includes(".m4s") || l.includes(".m3u8") || l.includes(".ts") || l.includes(".mpd") || l.includes("init.mp4") || l.includes("mp4a") || l.includes("byterange") || l.includes("/pu/pl/")) return false;
    return l.includes(".mp4") || l.includes(".webm");
  }
  function isVideoThumb(u) { if (!u || typeof u !== "string") return false; const l = u.toLowerCase(); return l.includes("video_thumb") || l.includes("amplify_video") || l.includes("tweet_video"); }
  function extractMediaIdFromPoster(u) { if (!u || typeof u !== "string") return ""; const m = u.match(/(?:ext_tw_video_thumb|amplify_video_thumb|tweet_video_thumb)\/(\d{10,22})/); return m ? m[1] : ""; }
  function score(u) { const m = u.match(/\/(\d+)x(\d+)\//); return m ? parseInt(m[1], 10) * parseInt(m[2], 10) : 120000; }
  function top3Verified(urls) {
    const out = [], seen = new Set();
    [...urls].filter(isValidMp4).sort((a, b) => score(b) - score(a)).forEach(u => {
      const c = u.replace(/\\\//g, "/").replace(/\\u0026/g, "&").trim();
      const base = c.split("?")[0];
      if (!seen.has(base) && c.length > 24) { seen.add(base); out.push(c); }
    });
    return out.length <= 3 ? out : [out[0], out[Math.floor(out.length / 2)], out[out.length - 1]];
  }
  function extractTweetId(art) {
    if (art) { for (const a of art.querySelectorAll('a[href*="/status/"]')) { const m = (a.getAttribute("href") || "").match(/\/status\/(\d{15,22})/); if (m) return m[1]; } }
    return (location.href.match(/\/status\/(\d{15,22})/) || [])[1] || "";
  }
  function extractFromScopedFiber(scopeEl) {
    const found = []; if (!scopeEl) return found;
    const vis = new WeakSet();
    function pullUrlsFromStr(s) {
      if (!s || typeof s !== "string" || (!s.includes("video.twimg.com") && !s.includes(".mp4"))) return;
      const unesc = s.replace(/\\\//g, "/").replace(/\\u0026/g, "&");
      (unesc.match(/https?:\/\/video\.twimg\.com[^"'\s\\]+\.mp4[^"'\s\\]*/gi) || []).forEach(u => found.push(u));
    }
    function walkFiber(obj, dep) {
      if (!obj || typeof obj !== "object" || dep > 18 || vis.has(obj)) return;
      vis.add(obj);
      if (Array.isArray(obj)) { for (let i = 0; i < Math.min(obj.length, 32); i++) walkFiber(obj[i], dep + 1); return; }
      const list = (obj.video_info && Array.isArray(obj.video_info.variants)) ? obj.video_info.variants : (Array.isArray(obj.variants) ? obj.variants : null);
      if (list) list.forEach(v => { if (v && v.url && isValidMp4(v.url) && (!v.content_type || v.content_type.includes("mp4"))) found.push(v.url); });
      if (typeof obj.string_value === "string") pullUrlsFromStr(obj.string_value);
      for (const k in obj) {
        if (k === "return" || k === "_owner" || k === "stateNode" || k === "alternate" || k === "sibling") continue;
        try { const val = obj[k]; if (typeof val === "string") pullUrlsFromStr(val); else if (val && typeof val === "object") walkFiber(val, dep + 1); } catch (e) {}
      }
    }
    const nodes = [scopeEl, ...scopeEl.querySelectorAll("video,[data-testid='videoPlayer'],[data-testid='card.wrapper'],[data-testid='tweetPhoto'],div")].slice(0, 50);
    for (const el of nodes) for (const k in el) if (k.startsWith("__reactProps") || k.startsWith("__reactFiber")) walkFiber(el[k], 0);
    return found;
  }
  function collectVideoForArticle(art, vid) {
    const arr = [], scope = art || (vid ? vid.closest("div") : null);
    if (vid && isValidMp4(vid.currentSrc || vid.src)) arr.push(vid.currentSrc || vid.src);
    if (vid) vid.querySelectorAll("source").forEach(s => { if (isValidMp4(s.src)) arr.push(s.src); });
    let posterMediaId = vid ? extractMediaIdFromPoster(vid.poster) : "";
    if (!posterMediaId && scope) { const t = scope.querySelector('img[src*="video_thumb"],img[src*="amplify_video"],img[src*="tweet_video"]'); if (t) posterMediaId = extractMediaIdFromPoster(t.src); }
    if (posterMediaId) { try { performance.getEntriesByType("resource").forEach(e => { if (isValidMp4(e.name) && e.name.includes(posterMediaId)) arr.push(e.name); }); } catch (e) {} }
    if (scope) extractFromScopedFiber(scope).forEach(u => arr.push(u));
    return top3Verified(arr);
  }
  function openSheet(items, mediaType, loadingMsg) {
    const old = document.getElementById("_b40_dl"); if (old) old.remove();
    const m = document.createElement("div"); m.id = "_b40_dl";
    m.style.cssText = "position:fixed;left:50%;bottom:54px;transform:translateX(-50%);z-index:2147483647;width:236px;max-width:85vw;background:rgba(16,12,24,0.78);color:#FFF5EB;border:1.5px solid rgba(0,245,212,0.78);border-radius:14px;padding:7px 8px;box-shadow:0 8px 24px rgba(0,0,0,0.68);font-family:system-ui,sans-serif;font-size:10.5px;backdrop-filter:blur(6px);";
    m.innerHTML = '<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:5px;"><b style="color:#00F5D4;font-size:10.5px;">📥 ' + (mediaType || 'Media') + '</b><span id="_b40_dx" style="color:#FB7185;font-weight:900;cursor:pointer;padding:1px 5px;font-size:11px;">✕</span></div><div id="_b40_db"></div>';
    document.body.appendChild(m);
    document.getElementById("_b40_dx").onclick = () => m.remove();
    const db = document.getElementById("_b40_db");
    if (loadingMsg) { db.innerHTML = "<div style='color:#38BDF8;font-size:10px;'>⏳ " + loadingMsg + "</div>"; return; }
    if (!items || !items.length) { db.innerHTML = "<div style='color:#FDA4AF;font-size:10px;'>⚠️ সরাসরি MP4 পাওয়া যায়নি — ভিডিওটি খুলে আবার চেষ্টা করো।</div>"; return; }
    const tiers = ["🔥 HD", "⚡ SD", "📦 Low"];
    items.slice(0, 3).forEach((u, i) => {
      const res = (u.match(/\/(\d+x\d+)\//) || [])[1] || "";
      const row = document.createElement("div"); row.style.cssText = "display:flex;align-items:center;gap:4px;background:rgba(30,22,40,0.78);border:1px solid rgba(246,201,94,0.35);border-radius:9px;padding:4px 5px;margin-bottom:4px;";
      const lbl = document.createElement("span"); lbl.textContent = tiers[i] + (res ? " " + res.split("x")[0] + "p" : ""); lbl.style.cssText = "flex:1;font-size:9.8px;font-weight:800;color:#FDE68A;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;";
      const bPl = document.createElement("button"); bPl.textContent = "▶"; bPl.style.cssText = "background:#38BDF8;color:#04131C;border:0;border-radius:6px;padding:4px 7px;font-weight:900;font-size:10px;";
      bPl.onclick = () => { if (window.B40Bridge && window.B40Bridge.openInNewTab) window.B40Bridge.openInNewTab(u); else window.open(u, "_blank"); m.remove(); };
      const bCp = document.createElement("button"); bCp.textContent = "📋"; bCp.style.cssText = "background:#F59E0B;color:#1A0B05;border:0;border-radius:6px;padding:4px 7px;font-weight:900;font-size:10px;";
      bCp.onclick = () => { if (window.B40Bridge) window.B40Bridge.copyText("Media URL", u); m.remove(); };
      const bDl = document.createElement("button"); bDl.textContent = "📥"; bDl.style.cssText = "background:#10B981;color:#FFF;border:0;border-radius:6px;padding:4px 8px;font-weight:900;font-size:10px;";
      bDl.onclick = () => { if (window.B40Bridge) window.B40Bridge.downloadUrl(u); m.remove(); };
      row.appendChild(lbl); row.appendChild(bPl); row.appendChild(bCp); row.appendChild(bDl); db.appendChild(row);
    });
  }
  function resolveOrShow(art, vid) {
    const items = collectVideoForArticle(art, vid);
    if (items.length) { openSheet(items, "Video (Verified)"); return; }
    const tid = extractTweetId(art);
    if (tid && window.B40Bridge && window.B40Bridge.resolveTweetMedia) {
      openSheet([], "Video Card", "Video Card/Blob লিংক বের করা হচ্ছে...");
      window.B40Bridge.resolveTweetMedia(tid);
      return;
    }
    openSheet([], "Video");
  }
  function scanCurrent() {
    const cy = window.innerHeight / 2, arts = [...document.querySelectorAll("article")];
    const art = arts.find(a => { const r = a.getBoundingClientRect(); return r.top <= cy && r.bottom >= cy; }) || arts[0];
    if (!art) { resolveOrShow(null, null); return; }
    const vid = art.querySelector("video");
    if (vid || art.querySelector('[data-testid="videoPlayer"],[data-testid="videoComponent"],[data-testid="card.wrapper"]')) { resolveOrShow(art, vid); return; }
    const im = art.querySelector('img[src*="pbs.twimg.com/media"]');
    if (im && im.src && !isVideoThumb(im.src)) {
      const rawImg = im.src.includes("name=") ? im.src.replace(/name=[a-z0-9_]+/i, "name=orig") : im.src + (im.src.includes("?") ? "&name=orig" : "?name=orig");
      openSheet([rawImg, rawImg.replace("name=orig", "name=large"), rawImg.replace("name=orig", "name=medium")], "Image (Verified)"); return;
    }
    resolveOrShow(art, null);
  }
  document.addEventListener("contextmenu", e => {
    const t = e.target; if (!t || !window.B40Bridge) return;
    if (window.B40Bridge.isMediaGrabberEnabled && !window.B40Bridge.isMediaGrabberEnabled()) return;
    if (t.closest && t.closest('[data-testid="tweetText"],input,textarea,[role="textbox"],p,h1,h2,h3')) return;
    if (window.getSelection && String(window.getSelection()).trim().length > 0) return;
    const art = t.closest ? t.closest("article") : null;
    const vBox = t.tagName === "VIDEO" ? t : (t.closest ? t.closest("[data-testid='videoPlayer'],[data-testid='videoComponent'],[data-testid='card.wrapper'],video") : null);
    const isImg = t.tagName === "IMG";
    if (vBox || (isImg && isVideoThumb(t.src))) {
      e.preventDefault(); e.stopPropagation();
      resolveOrShow(art, vBox ? (vBox.tagName === "VIDEO" ? vBox : vBox.querySelector("video")) : (art ? art.querySelector("video") : null));
      return;
    }
    if (isImg && t.src && t.src.startsWith("http") && !t.src.includes("emoji") && !isVideoThumb(t.src)) {
      e.preventDefault(); e.stopPropagation();
      const rawImg = t.src.includes("pbs.twimg.com") ? (t.src.includes("name=") ? t.src.replace(/name=[a-z0-9_]+/i, "name=orig") : t.src + (t.src.includes("?") ? "&name=orig" : "?name=orig")) : t.src;
      openSheet(t.src.includes("pbs.twimg.com") ? [rawImg, rawImg.replace("name=orig", "name=large"), rawImg.replace("name=orig", "name=medium")] : [rawImg], "Image (Verified)");
    }
  }, true);
  window.__b40Sniff = { openSheet, scanCurrent };
})();
