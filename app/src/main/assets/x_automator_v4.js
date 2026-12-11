(function() {
  if (window.__b40Auto) return;

  (function installSafeLandingHelper() {
    try {
      if (!location.hostname.includes("x.com") && !location.hostname.includes("twitter.com")) return;
      if (!document.getElementById("_b40_x_stable")) {
        const st = document.createElement("style");
        st.id = "_b40_x_stable";
        st.textContent = `
          #credential_picker_container, iframe[src*="accounts.google.com/gsi"] {
            display: none !important; height: 0 !important; pointer-events: none !important;
          }
          html, body { min-height: 100dvh !important; overflow-anchor: none !important; }
        `;
        (document.head || document.documentElement).appendChild(st);
      }

      function isProtectedXRoute() {
        const p = (location.pathname || "").toLowerCase();
        if (p.includes("setup_profile") || p.includes("settings") || p.includes("compose") || p.includes("messages") || p.includes("notifications") || p.includes("home")) return true;
        if (document.querySelector('[data-testid="AppTabBar_Profile_Link"]')) return true;
        return false;
      }

      function isOwnUi(t) { return t && t.closest && t.closest("#_b40_pop, #_b40c_box, #_b40_dl"); }

      function findLandingSignInBtn() {
        if (isProtectedXRoute()) return null;
        const p = (location.pathname || "").toLowerCase();
        if (p !== "/" && p !== "") return null;
        return document.querySelector('a[data-testid="loginButton"], a[href="/login"], a[href*="/i/flow/login"]') || null;
      }

      let lastLockFire = 0;
      document.addEventListener("click", function(e) {
        if (isProtectedXRoute()) return;
        const t = e.target;
        if (isOwnUi(t)) return;
        if (t && t.closest && t.closest('a, button, input, textarea, [role="button"]')) return;
        const now = Date.now();
        if (now - lastLockFire < 400) return;
        const signBtn = findLandingSignInBtn();
        if (signBtn) {
          lastLockFire = now;
          signBtn.click();
        }
      }, false);
    } catch (e) {}
  })();

  let reportedUser = "";
  let lastStatus = "";
  const RESERVED = new Set(["home","explore","notifications","messages","i","settings","login","signup","x","twitter","search","compose","tos","privacy","help","about","jobs","download"]);

  function reportUsername(u) {
    if (!u || typeof u !== "string") return;
    const clean = u.replace("@", "").trim();
    if (!/^[A-Za-z0-9_]{1,15}$/.test(clean)) return;
    if (RESERVED.has(clean.toLowerCase())) return;
    if (reportedUser === clean) return;
    reportedUser = clean;
    if (window.B40Bridge && window.B40Bridge.onUserDetected) {
      window.B40Bridge.onUserDetected(clean);
    }
  }

  function reportLiveStatus(st) {
    if (!st || lastStatus === st) return;
    lastStatus = st;
    if (st === "SUSPENDED" && window.B40Bridge && window.B40Bridge.onAccountSuspended) {
      window.B40Bridge.onAccountSuspended();
    } else if (st === "LIVE" && window.B40Bridge && window.B40Bridge.onAccountLiveRecovered) {
      window.B40Bridge.onAccountLiveRecovered(reportedUser);
    }
  }

  function scanDomForUsernameAndState() {
    try {
      // 1. Profile tab link in bottom/side nav
      const profLink = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (profLink) {
        const href = (profLink.getAttribute("href") || "").replace(/^\/+/, "").split("/")[0];
        if (href) reportUsername(href);
      }
      // 2. Account switcher button
      const acctBtn = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (acctBtn) {
        const m = (acctBtn.innerText || "").match(/@([A-Za-z0-9_]{1,15})/);
        if (m) reportUsername(m[1]);
      }
      // 3. Own profile header / onboarding username display
      const userNameBox = document.querySelector('[data-testid="UserName"]');
      if (userNameBox && (document.querySelector('[data-testid="editProfileButton"]') || location.pathname.includes("setup_profile"))) {
        const m2 = (userNameBox.innerText || "").match(/@([A-Za-z0-9_]{1,15})/);
        if (m2) reportUsername(m2[1]);
      }
      // 4. Inline scripts / state JSON screen_name
      if (!reportedUser) {
        const scripts = document.querySelectorAll("script");
        for (let i = 0; i < Math.min(scripts.length, 15); i++) {
          const txt = scripts[i].textContent || "";
          if (txt.includes("screen_name")) {
            const m3 = txt.match(/"screen_name"\s*:\s*"([A-Za-z0-9_]{1,15})"/);
            if (m3 && !RESERVED.has(m3[1].toLowerCase())) {
              reportUsername(m3[1]);
              break;
            }
          }
        }
      }

      // 5. Real-time Suspended vs Live detection (handles recovery from Suspended -> Live too!)
      const u = (location.href || "").toLowerCase();
      const bodyTxt = (document.body?.innerText || "").slice(0, 900).toLowerCase();
      if (u.includes("/account/access") || bodyTxt.includes("your account is suspended") || bodyTxt.includes("your account has been locked")) {
        reportLiveStatus("SUSPENDED");
      } else if (profLink || document.querySelector('[data-testid="primaryColumn"] article')) {
        reportLiveStatus("LIVE");
      }
    } catch (e) {}
  }

  // Smooth 120Hz-safe lightweight heartbeat (NO heavy MutationObserver blocking scroll frames!)
  setInterval(() => { if (!document.hidden) scanDomForUsernameAndState(); }, 4200);
  setTimeout(scanDomForUsernameAndState, 900);

  let running = false, timer = null, done = 0, target = 50, action = "mix", keyword = "", replyText = "";
  let useHumanCap = false, minMs = 40, maxMs = 280, minimized = false;
  const seen = new WeakSet();

  function stop(msg) {
    running = false;
    if (timer) { clearTimeout(timer); timer = null; }
    const st = document.getElementById("_b40_st");
    if (st) st.textContent = msg || "⏹ বন্ধ করা হয়েছে";
    updateMiniBadge();
  }

  function updateMiniBadge() {
    const mini = document.getElementById("_b40_mini");
    if (mini) mini.textContent = (running ? "⚡ " : "⏸ ") + done + "/" + target;
  }

  function safeClick(btn) {
    if (!btn || btn.disabled) return false;
    if (btn.tagName === "A" || (btn.closest && btn.closest("a[href^='http']"))) return false;
    try { btn.scrollIntoView({ behavior: "auto", block: "center" }); btn.click(); return true; } catch (e) { return false; }
  }

  function spinText(raw) {
    return (raw || "").replace(/\{([^{}]+)\}/g, (_, g) => {
      const p = g.split("|");
      return p[Math.floor(Math.random() * p.length)];
    });
  }

  function findNext() {
    if (action === "scroll") return { __scrollOnly: true };
    let sel = '[data-testid="like"]';
    if (action === "follow") sel = '[data-testid$="-follow"]';
    else if (action === "bookmark") sel = '[data-testid="bookmark"]';
    else if (action === "retweet") sel = '[data-testid="retweet"]';
    else if (action === "reply") sel = '[data-testid="reply"]';
    else if (action === "unlike") sel = '[data-testid="unlike"]';
    else if (action === "unfollow") sel = '[data-testid$="-unfollow"]';
    else if (action === "mix") {
      const pool = ['[data-testid="like"]', '[data-testid="bookmark"]', '[data-testid$="-follow"]', '[data-testid="retweet"]'];
      sel = pool[Math.floor(Math.random() * pool.length)];
    }
    for (const btn of document.querySelectorAll(sel)) {
      if (seen.has(btn)) continue;
      const r = btn.getBoundingClientRect();
      if (r.width === 0 || r.height === 0) continue;
      if (keyword) {
        const art = btn.closest ? btn.closest("article") : null;
        if (!art || !art.innerText.toLowerCase().includes(keyword.toLowerCase())) continue;
      }
      return btn;
    }
    return null;
  }

  function nextDelayMs() {
    if (!useHumanCap) return 30 + Math.floor(Math.random() * 290);
    const lo = Math.max(20, Math.min(2000, minMs));
    const hi = Math.max(lo, Math.min(2000, maxMs));
    return lo + Math.floor(Math.random() * (hi - lo + 1));
  }

  function step() {
    if (!running) return;
    if (done >= target) {
      if (window.B40Bridge) window.B40Bridge.awardPoints(30, "Storm " + action + " x" + done);
      stop("🎉 সম্পন্ন! মোট " + done + "/" + target + " সফল ✓");
      return;
    }
    const st = document.getElementById("_b40_st");
    const btn = findNext();
    if (!btn) {
      window.scrollBy({ top: 520 + Math.floor(Math.random() * 380), behavior: "auto" });
      if (st) st.textContent = `⚡ স্ক্রল করে টার্গেট খুঁজছে... (${done}/${target})`;
      updateMiniBadge();
      timer = setTimeout(step, 280);
      return;
    }
    if (btn.__scrollOnly) {
      window.scrollBy({ top: 480 + Math.floor(Math.random() * 320), behavior: "auto" });
      done++;
      const d = nextDelayMs();
      if (st) st.textContent = `👀 Feed Boost ${done}/${target} (${d}ms)`;
      updateMiniBadge();
      timer = setTimeout(step, d);
      return;
    }
    seen.add(btn);
    if (safeClick(btn)) {
      if (action === "retweet" || btn.getAttribute("data-testid") === "retweet") {
        setTimeout(() => document.querySelector('[data-testid="retweetConfirm"]')?.click(), 120);
      }
      if (action === "unfollow") {
        setTimeout(() => document.querySelector('[data-testid="confirmationSheetConfirm"]')?.click(), 120);
      }
      if (action === "reply") {
        setTimeout(() => {
          const tb = document.querySelector('[data-testid="tweetTextarea_0"],[role="textbox"]');
          if (tb) {
            tb.focus();
            const txt = spinText(replyText || "{🔥 Fire clip!|💯 Worth watching!|⚡ Insane post!}");
            document.execCommand("insertText", false, txt);
            setTimeout(() => document.querySelector('[data-testid*="tweetButton"]')?.click(), 180);
          }
        }, 250);
      }
      done++;
      const d = nextDelayMs();
      if (st) st.textContent = `⚡ ${done}/${target} • ${d}ms তুফান স্পিড`;
      updateMiniBadge();
      timer = setTimeout(step, d);
    } else {
      timer = setTimeout(step, 140);
    }
  }

  function makeDraggable(el, handle) {
    let dragging = false, sx = 0, sy = 0, ox = 0, oy = 0, moved = false;
    handle.addEventListener("touchstart", e => {
      const t = e.touches[0]; const r = el.getBoundingClientRect();
      el.style.transform = "none"; el.style.left = r.left + "px"; el.style.top = r.top + "px"; el.style.right = "auto";
      sx = t.clientX; sy = t.clientY; ox = r.left; oy = r.top; dragging = true; moved = false;
    }, { passive: true });
    handle.addEventListener("touchmove", e => {
      if (!dragging) return;
      const t = e.touches[0]; const dx = t.clientX - sx, dy = t.clientY - sy;
      if (Math.hypot(dx, dy) > 6) moved = true;
      const nx = Math.max(6, Math.min(window.innerWidth - el.offsetWidth - 6, ox + dx));
      const ny = Math.max(46, Math.min(window.innerHeight - el.offsetHeight - 10, oy + dy));
      el.style.left = nx + "px"; el.style.top = ny + "px";
    }, { passive: true });
    handle.addEventListener("touchend", () => { dragging = false; if (minimized && !moved) toggleMinimize(false); }, { passive: true });
  }

  function toggleMinimize(min) {
    minimized = min;
    const full = document.getElementById("_b40_full_body");
    const mini = document.getElementById("_b40_mini");
    const box = document.getElementById("_b40_pop");
    if (!full || !mini || !box) return;
    if (min) {
      full.style.display = "none"; mini.style.display = "flex";
      box.style.width = "auto"; box.style.padding = "7px 12px"; box.style.borderRadius = "999px";
      box.style.left = "auto"; box.style.right = "10px"; updateMiniBadge();
    } else {
      full.style.display = "block"; mini.style.display = "none";
      box.style.width = "296px"; box.style.padding = "11px"; box.style.borderRadius = "16px";
    }
  }

  function open(mode, title) {
    action = mode || "mix";
    let box = document.getElementById("_b40_pop");
    if (!box) {
      box = document.createElement("div");
      box.id = "_b40_pop";
      box.style.cssText = "position:fixed;left:50%;top:62px;transform:translateX(-50%);z-index:2147483647;width:296px;background:rgba(28,12,8,0.96);color:#FFF5EB;border:2px solid #F4C95D;border-radius:18px;padding:11px;box-shadow:0 14px 36px rgba(0,0,0,0.95);font-family:system-ui,sans-serif;font-size:11.5px;backdrop-filter:blur(8px);";
      box.innerHTML = `
        <div id="_b40_mini" style="display:none;align-items:center;gap:6px;font-weight:900;color:#F4C95D;font-size:12px;cursor:pointer;">⚡ 0/50</div>
        <div id="_b40_full_body">
          <div id="_b40_drag" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:7px;cursor:move;">
            <b id="_b40_ttl" style="color:#F4C95D;font-size:12px;">🍫 Anti V1 Storm Runner</b>
            <div style="display:flex;gap:6px;align-items:center;">
              <span id="_b40_min_btn" style="background:#3B1D15;color:#F4C95D;border-radius:6px;padding:2px 8px;font-weight:900;cursor:pointer;">—</span>
              <span id="_b40_x" style="background:#450A0A;color:#FB7185;border-radius:6px;padding:2px 7px;font-weight:900;cursor:pointer;">✕</span>
            </div>
          </div>
          <div style="display:flex;gap:4px;margin-bottom:6px;">
            <button class="_b40_p" data-n="25" style="flex:1;background:#3B1D15;color:#F4C95D;border:1px solid #F4C95D;border-radius:7px;padding:5px 2px;font-weight:800;">25</button>
            <button class="_b40_p" data-n="50" style="flex:1;background:#3B1D15;color:#10B981;border:1px solid #10B981;border-radius:7px;padding:5px 2px;font-weight:800;">50</button>
            <button class="_b40_p" data-n="100" style="flex:1;background:#3B1D15;color:#F59E0B;border:1px solid #F59E0B;border-radius:7px;padding:5px 2px;font-weight:800;">100</button>
            <button class="_b40_p" data-n="200" style="flex:1;background:#3B1D15;color:#A855F7;border:1px solid #A855F7;border-radius:7px;padding:5px 2px;font-weight:800;">200</button>
            <button class="_b40_p" data-n="500" style="flex:1;background:#3B1D15;color:#EC4899;border:1px solid #EC4899;border-radius:7px;padding:5px 2px;font-weight:800;">500</button>
          </div>
          <div style="display:flex;gap:5px;margin-bottom:6px;">
            <input id="_b40_cnt" type="number" min="1" max="1000" value="50" placeholder="সংখ্যা" style="width:76px;background:#24110C;color:#fff;border:1px solid #6E3A28;border-radius:8px;padding:6px;font-size:11.5px;font-weight:700;">
            <input id="_b40_kw" placeholder="কীওয়ার্ড ফিল্টার (ঐচ্ছিক)" style="flex:1;background:#24110C;color:#fff;border:1px solid #6E3A28;border-radius:8px;padding:6px;font-size:11px;">
          </div>
          <input id="_b40_rep" placeholder="Auto Reply Spintax ({Nice!|🔥 Fire!})" style="display:none;width:100%;box-sizing:border-box;background:#24110C;color:#FDE68A;border:1px solid #F59E0B;border-radius:8px;padding:6px;margin-bottom:6px;font-size:11px;">
          <div style="background:#1F0E0A;border:1px solid #6E3A28;border-radius:8px;padding:6px;margin-bottom:6px;">
            <label style="display:flex;align-items:center;justify-content:space-between;font-size:10.5px;color:#FFF5EB;">
              <span><input type="checkbox" id="_b40_cap_on"> Human Delay (≤ 2s, ডিফল্ট OFF = তুফান)</span>
            </label>
            <div id="_b40_cap_row" style="display:none;gap:5px;margin-top:5px;">
              <input id="_b40_min_ms" type="number" min="20" max="2000" value="250" placeholder="Min ms" style="flex:1;background:#24110C;color:#F4C95D;border:1px solid #6E3A28;border-radius:6px;padding:4px;font-size:10.5px;">
              <input id="_b40_max_ms" type="number" min="50" max="2000" value="1400" placeholder="Max ≤2000ms" style="flex:1;background:#24110C;color:#10B981;border:1px solid #6E3A28;border-radius:6px;padding:4px;font-size:10.5px;">
            </div>
            <div style="display:flex;align-items:center;gap:6px;margin-top:5px;">
              <span style="font-size:10px;color:#C8A998;">Opacity:</span>
              <input id="_b40_op" type="range" min="25" max="100" value="96" style="flex:1;height:14px;">
            </div>
          </div>
          <div style="display:flex;gap:6px;">
            <button id="_b40_go" style="flex:1;background:linear-gradient(135deg,#F4C95D,#E08E45);color:#1A0B05;border:0;border-radius:8px;padding:8px;font-weight:900;font-size:12px;">🚀 তুফান শুরু করো</button>
            <button id="_b40_stp" style="background:#EF4444;color:#fff;border:0;border-radius:8px;padding:8px 12px;font-weight:900;font-size:12px;">⏹</button>
          </div>
          <div id="_b40_st" style="color:#F4C95D;font-size:10.5px;margin-top:6px;text-align:center;">⚡ Anti V1 Storm Engine Ready</div>
        </div>
      `;
      document.body.appendChild(box);
      makeDraggable(box, document.getElementById("_b40_drag"));
      makeDraggable(box, document.getElementById("_b40_mini"));
      document.getElementById("_b40_min_btn").onclick = () => toggleMinimize(true);
      document.getElementById("_b40_x").onclick = () => { stop(); box.style.display = "none"; };
      document.getElementById("_b40_stp").onclick = () => stop("⏹ বন্ধ করা হয়েছে");
      document.getElementById("_b40_cap_on").onchange = e => {
        useHumanCap = e.target.checked;
        document.getElementById("_b40_cap_row").style.display = useHumanCap ? "flex" : "none";
      };
      document.getElementById("_b40_op").oninput = e => {
        box.style.opacity = (parseInt(e.target.value, 10) / 100).toFixed(2);
      };
      box.querySelectorAll("._b40_p").forEach(b => b.onclick = () => document.getElementById("_b40_cnt").value = b.getAttribute("data-n"));
      document.getElementById("_b40_go").onclick = () => {
        target = Math.max(1, Math.min(1000, parseInt(document.getElementById("_b40_cnt").value, 10) || 50));
        keyword = document.getElementById("_b40_kw").value.trim();
        replyText = document.getElementById("_b40_rep").value.trim();
        useHumanCap = document.getElementById("_b40_cap_on").checked;
        minMs = Math.max(20, Math.min(2000, parseInt(document.getElementById("_b40_min_ms").value, 10) || 250));
        maxMs = Math.max(minMs, Math.min(2000, parseInt(document.getElementById("_b40_max_ms").value, 10) || 1400));
        done = 0; running = true;
        document.getElementById("_b40_st").textContent = `⚡ চলছে (0/${target})...`;
        updateMiniBadge();
        step();
      };
    }
    box.style.display = "";
    toggleMinimize(false);
    document.getElementById("_b40_rep").style.display = (action === "reply") ? "block" : "none";
    document.getElementById("_b40_ttl").textContent = "🍫 " + (title || "Anti V1 Storm Runner");
  }


  document.addEventListener("click", function(e) {
    try {
      if (!window.B40Bridge || !window.B40Bridge.onUserAction) return;
      const btn = e.target && e.target.closest ? e.target.closest('[data-testid="like"],[data-testid="unlike"],[data-testid="reply"],[data-testid="retweet"],[data-testid="bookmark"],[data-testid*="tweetButton"]') : null;
      if (!btn) return;
      const dt = (btn.getAttribute("data-testid") || "").toLowerCase();
      if (dt.includes("like")) window.B40Bridge.onUserAction("LIKE");
      else if (dt.includes("reply")) window.B40Bridge.onUserAction("COMMENT");
      else if (dt.includes("retweet")) window.B40Bridge.onUserAction("RETWEET");
      else if (dt.includes("bookmark")) window.B40Bridge.onUserAction("BOOKMARK");
      else if (dt.includes("tweetbutton")) window.B40Bridge.onUserAction("POST");
    } catch (err) {}
  }, { passive: true, capture: true });

  window.__b40Auto = { open, stop };
})();
