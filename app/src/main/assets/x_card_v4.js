(function() {
  if (window.__b40Card) { window.__b40Card.open(); return; }
  const R = /card:\/\/\d{15,22}/;
  let cardUri = "", armed = false, autoPin = false;
  const origStr = JSON.stringify;
  JSON.stringify = function(x) {
    if (armed && cardUri && x && x.variables && "tweet_text" in x.variables) {
      x.variables.card_uri = cardUri; armed = false;
      const s = document.getElementById("_b40c_st"); if (s) s.textContent = "✓ HOOKED: " + cardUri;
      if (window.B40Bridge) window.B40Bridge.awardPoints(30, "X Video Card Post");
    }
    return origStr.apply(this, arguments);
  };
  function scanCard() {
    let f = (document.body.innerHTML.match(R) || [])[0] || "";
    if (!f) {
      const seen = new WeakSet();
      function walkObj(o, dep) {
        if (f || !o || typeof o !== "object" || dep > 7 || seen.has(o)) return;
        seen.add(o);
        for (const k in o) {
          if (f) return;
          if (k === "return" || k === "_owner" || k === "stateNode") continue;
          try {
            const v = o[k];
            if (typeof v === "string") { const m = v.match(R); if (m) { f = m[0]; return; } }
            else if (v && typeof v === "object") walkObj(v, dep + 1);
          } catch (e) {}
        }
      }
      document.querySelectorAll("article,[data-testid='card.wrapper'],div").forEach(el => {
        if (f) return;
        for (const k in el) if (k.startsWith("__react")) walkObj(el[k], 0);
      });
    }
    return f;
  }
  function open() {
    let b = document.getElementById("_b40c_box");
    if (!b) {
      b = document.createElement("div"); b.id = "_b40c_box";
      b.style.cssText = "position:fixed;top:64px;left:50%;transform:translateX(-50%);z-index:2147483647;width:292px;background:linear-gradient(145deg,#3B1D15,#160A07);color:#FFF5EB;border:2px solid #F4C95D;border-radius:18px;padding:12px;box-shadow:0 16px 40px rgba(0,0,0,0.96);font-family:system-ui,sans-serif;font-size:11.5px;";
      b.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:7px;">
          <b style="color:#F4C95D;font-size:13px;">🎬 Anti V1 Video Card Post</b>
          <span id="_b40c_x" style="color:#EF4444;font-weight:900;cursor:pointer;padding:2px 7px;">✕</span>
        </div>
        <div style="display:flex;gap:5px;margin-bottom:6px;">
          <input id="_b40c_uri" placeholder="card://..." style="flex:1;background:#24110C;color:#10B981;border:1px solid #F4C95D;border-radius:8px;padding:6px;font-size:11px;">
          <button id="_b40c_scan" style="background:#F4C95D;color:#1A0B05;border:0;border-radius:8px;padding:6px 10px;font-weight:900;">XRay</button>
        </div>
        <textarea id="_b40c_cap" placeholder="ক্যাপশন ({Watch|Full} clip 🔥)" style="width:100%;box-sizing:border-box;height:54px;background:#24110C;color:#fff;border:1px solid #6E3A28;border-radius:8px;padding:6px;margin-bottom:6px;font-size:11.5px;"></textarea>
        <label style="display:block;margin-bottom:7px;color:#FFF5EB;font-size:11px;"><input type="checkbox" id="_b40c_pin"> পোস্টের পর অটো-পিন (Auto Pin)</label>
        <button id="_b40c_go" style="width:100%;background:linear-gradient(135deg,#F4C95D,#E08E45);color:#1A0B05;border:0;border-radius:9px;padding:9px;font-weight:900;">🚀 AUTO CARD POST</button>
        <div id="_b40c_st" style="color:#F59E0B;font-size:10.5px;margin-top:6px;text-align:center;">XRay চেপে card:// ধরে পোস্ট করো</div>
      `;
      document.body.appendChild(b);
      document.getElementById("_b40c_x").onclick = () => b.style.display = "none";
      document.getElementById("_b40c_scan").onclick = () => {
        const m = scanCard();
        if (m) { cardUri = m; document.getElementById("_b40c_uri").value = m; document.getElementById("_b40c_st").textContent = "✓ পাওয়া গেছে: " + m; }
        else document.getElementById("_b40c_st").textContent = "⚠️ পেজে card:// পাওয়া যায়নি";
      };
      document.getElementById("_b40c_go").onclick = () => {
        cardUri = document.getElementById("_b40c_uri").value.trim();
        if (!R.test(cardUri)) { document.getElementById("_b40c_st").textContent = "✕ সঠিক card:// URI দাও!"; return; }
        let cap = document.getElementById("_b40c_cap").value.replace(/\{([^{}]+)\}/g, (_, g) => { const p = g.split("|"); return p[Math.floor(Math.random() * p.length)]; });
        armed = true; autoPin = document.getElementById("_b40c_pin").checked;
        b.style.display = "none";
        let tries = 0, iv = setInterval(() => {
          const tb = document.querySelector('[data-testid="tweetTextarea_0"],[role="textbox"]');
          if (tb) {
            clearInterval(iv); tb.focus();
            if (cap) document.execCommand("insertText", false, cap);
            setTimeout(() => {
              document.querySelector('[data-testid*="tweetButton"]')?.click();
              if (autoPin) setTimeout(() => { document.querySelector('[data-testid="caret"]')?.click(); setTimeout(() => [...document.querySelectorAll('[role="menuitem"]')].find(e => /Pin/i.test(e.textContent))?.click(), 450); }, 1600);
            }, 450);
          } else {
            if (tries === 0 || tries === 5) document.querySelector('[data-testid*="Tweet_Button"],a[href="/compose/post"]')?.click();
            if (++tries > 12) clearInterval(iv);
          }
        }, 250);
      };
    }
    b.style.display = "";
    const autoFound = scanCard();
    if (autoFound && !cardUri) { cardUri = autoFound; document.getElementById("_b40c_uri").value = autoFound; }
  }
  window.__b40Card = { open };
})();
