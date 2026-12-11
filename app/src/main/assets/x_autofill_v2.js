(function() {
  if (window.__av2AfInit) return;
  window.__av2AfInit = 1;

  function isTargetRoute() {
    const p = (location.pathname || "").toLowerCase();
    return p.includes("/i/flow/") || p.includes("/i/jf/") || p.includes("signup") || p.includes("setup_profile") || p.includes("/settings/profile");
  }

  function setReactVal(el, val) {
    if (!el || !val) return false;
    try {
      const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      const desc = Object.getOwnPropertyDescriptor(proto, "value");
      el.focus();
      if (desc && desc.set) desc.set.call(el, val); else el.value = val;
      el.dispatchEvent(new Event("input", { bubbles: true }));
      el.dispatchEvent(new Event("change", { bubbles: true }));
      return true;
    } catch (e) { return false; }
  }

  function setSelectVal(sel, valStr) {
    if (!sel) return false;
    try {
      const opts = [...sel.options];
      const match = opts.find(o => o.value === valStr || o.text.toLowerCase().includes(valStr.toLowerCase()));
      if (match) {
        sel.value = match.value;
        sel.dispatchEvent(new Event("change", { bubbles: true }));
        return true;
      }
    } catch (e) {}
    return false;
  }

  let curPersona = null;
  let creatorActive = false;
  let followDone = 0;
  let userRetryCount = 0;

  function getPersona() {
    if (curPersona) return curPersona;
    try {
      if (window.B40Bridge && window.B40Bridge.getFreshPersonaJson) {
        const raw = window.B40Bridge.getFreshPersonaJson();
        if (raw) { curPersona = JSON.parse(raw); return curPersona; }
      }
    } catch (e) {}
    const r = Math.floor(100 + Math.random() * 899);
    curPersona = { full_name: "Elena Vega", username: "elena_v" + r, password: "El#" + (10000 + r * 17) + "v!", bio: "Visual curator & design", website: "https://linktr.ee/elena_v" + r, dob: "May 14, 1996" };
    return curPersona;
  }

  function mutateUsername(base) {
    const clean = (base || "user_x").replace(/\d+$/, "").replace(/[^a-zA-Z0-9_]/g, "").slice(0, 9);
    const num = Math.floor(10 + Math.random() * 899);
    return (clean + "_" + num).slice(0, 14);
  }

  function tryAttachAvatarFile() {
    try {
      const fileInput = document.querySelector('input[type="file"][accept*="image"]');
      if (!fileInput || fileInput.dataset.av2Done) return false;
      if (window.B40Bridge && window.B40Bridge.getGeneratedAvatarBase64) {
        const b64 = window.B40Bridge.getGeneratedAvatarBase64();
        if (b64 && b64.length > 200) {
          const bin = atob(b64);
          const arr = new Uint8Array(bin.length);
          for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
          const file = new File([arr], "avatar_" + Date.now() + ".jpg", { type: "image/jpeg" });
          const dt = new DataTransfer();
          dt.items.add(file);
          fileInput.files = dt.files;
          fileInput.dataset.av2Done = "1";
          fileInput.dispatchEvent(new Event("change", { bubbles: true }));
          return true;
        }
      }
    } catch (e) {}
    return false;
  }

  function clickButtonByText(patterns) {
    const btns = [...document.querySelectorAll('button, [role="button"]')];
    for (const pat of patterns) {
      const b = btns.find(el => {
        if (el.disabled || el.getAttribute("aria-disabled") === "true") return false;
        const txt = (el.innerText || "").trim();
        return pat.test(txt);
      });
      if (b) { b.click(); return true; }
    }
    return false;
  }

  function runCreatorStep() {
    if (!isTargetRoute()) return;
    const p = getPersona();
    const st = document.getElementById("_av2_af_st");

    // 1. DOB Selectors (Month, Day, Year)
    const selects = [...document.querySelectorAll("select")];
    if (selects.length >= 3) {
      const parts = (p.dob || "May 14, 1996").replace(",", "").split(/\s+/);
      setSelectVal(selects[0], parts[0] || "May");
      setSelectVal(selects[1], parts[1] || "14");
      setSelectVal(selects[2], parts[2] || "1996");
    }

    // 2. Name, Password, Bio, Website
    const nameEl = document.querySelector('input[name="name"], input[name="displayName"], input[autocomplete="name"]');
    const passEl = document.querySelector('input[name="password"], input[type="password"]');
    const bioEl  = document.querySelector('textarea[name="description"], textarea[data-testid="bio"]');
    const webEl  = document.querySelector('input[name="url"], input[type="url"]');
    if (nameEl && !nameEl.value) setReactVal(nameEl, p.full_name);
    if (passEl && !passEl.value) setReactVal(passEl, p.password);
    if (bioEl  && !bioEl.value)  setReactVal(bioEl,  p.bio);
    if (webEl  && !webEl.value)  setReactVal(webEl,  p.website);

    // 3. Smart @Username Check & Auto-Mutate if X says taken/unavailable!
    const userEl = document.querySelector('input[name="username"], input[autocomplete="username"]');
    if (userEl) {
      const bodyLow = (document.body.innerText || "").toLowerCase();
      const takenErr = bodyLow.includes("already been taken") || bodyLow.includes("unavailable") || bodyLow.includes("choose another");
      if (!userEl.value || (takenErr && userRetryCount < 12)) {
        if (takenErr) {
          userRetryCount++;
          p.username = mutateUsername(p.username);
        }
        setReactVal(userEl, p.username);
        if (st) st.textContent = "🎲 @User সেট হয়েছে: @" + p.username + (takenErr ? " (Auto-Retry #" + userRetryCount + ")" : "");
      }
    }

    // Save credentials back to Android DB automatically
    if (window.B40Bridge && window.B40Bridge.savePersonaCreds) {
      window.B40Bridge.savePersonaCreds(p.full_name || "", p.username || "", p.password || "", p.bio || "");
    }

    if (!creatorActive) return;

    // 4. Auto Profile Picture Attachment (Fallback: skips if not accepted after attempt)
    if (tryAttachAvatarFile()) {
      if (st) st.textContent = "🌸 Auto Avatar যুক্ত হয়েছে!";
      setTimeout(() => clickButtonByText([/^Apply$/i, /^Next$/i, /^Save$/i]), 900);
      return;
    }

    // 5. Auto Follow up to 20 accounts on onboarding follow step
    const followBtns = [...document.querySelectorAll('[data-testid$="-follow"]')].filter(b => !b.dataset.av2f);
    if (followBtns.length > 0 && followDone < 20) {
      const batch = followBtns.slice(0, Math.min(3, 20 - followDone));
      batch.forEach((b, i) => {
        b.dataset.av2f = "1";
        setTimeout(() => { try { b.click(); followDone++; } catch (e) {} }, i * 260);
      });
      if (st) st.textContent = "➕ Auto Follow: " + followDone + "/20";
      if (followDone >= 15) setTimeout(() => clickButtonByText([/^Next$/i, /^Continue$/i]), 1100);
      return;
    }

    // 6. Auto Topic Selection
    const topicChips = [...document.querySelectorAll('[role="checkbox"], [data-testid="TopicPill"]')].filter(el => el.getAttribute("aria-checked") !== "true");
    if (topicChips.length >= 3) {
      topicChips.slice(0, 3).forEach((el, i) => setTimeout(() => { try { el.click(); } catch (e) {} }, i * 220));
      setTimeout(() => clickButtonByText([/^Next$/i, /^Continue$/i]), 950);
      return;
    }

    // 7. Auto Skip Passkeys, Notifications & Advance Forward (Never stalls!)
    const txtLow = (document.body.innerText || "").toLowerCase();
    if (txtLow.includes("passkey") || txtLow.includes("turn on notifications") || txtLow.includes("allow notifications")) {
      clickButtonByText([/^Skip for now$/i, /^Not now$/i, /^Cancel$/i, /^Skip$/i]);
    } else if (!txtLow.includes("verification code") && !txtLow.includes("verify your email") && !txtLow.includes("authenticate")) {
      clickButtonByText([/^Next$/i, /^Continue$/i, /^Skip for now$/i]);
    }
  }

  let dismissedPath = "";
  function renderCreatorBar() {
    if (!isTargetRoute()) {
      const old = document.getElementById("_av2_af_bar");
      if (old) old.remove();
      return;
    }
    if (dismissedPath === location.pathname) return;
    const p = getPersona();

    let bar = document.getElementById("_av2_af_bar");
    if (!bar) {
      bar = document.createElement("div");
      bar.id = "_av2_af_bar";
      bar.style.cssText = "position:fixed;left:8px;right:8px;bottom:10px;z-index:2147483647;background:linear-gradient(145deg,#1A120E,#0E0806);color:#FFF7ED;border:1.5px solid #F6C95E;border-radius:16px;padding:9px 11px;box-shadow:0 12px 32px rgba(0,0,0,0.92);font-family:system-ui,sans-serif;font-size:11px;";
      bar.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px;">
          <b style="color:#F6C95E;font-size:11.8px;">🤖 Anti V2 Auto Account Creator</b>
          <span id="_av2_af_x" style="color:#FB7185;font-weight:900;cursor:pointer;padding:2px 7px;">✕</span>
        </div>
        <div id="_av2_af_info" style="font-size:10.5px;color:#E6CBB8;margin-bottom:6px;"></div>
        <div style="display:flex;gap:5px;">
          <button id="_av2_af_auto" style="flex:1.3;background:linear-gradient(135deg,#10B981,#059669);color:#fff;border:0;border-radius:9px;padding:7px 5px;font-weight:900;font-size:11px;">🚀 Auto Create (ON)</button>
          <button id="_av2_af_fill" style="flex:1;background:linear-gradient(135deg,#F6C95E,#D97706);color:#1A0B05;border:0;border-radius:9px;padding:7px 5px;font-weight:900;font-size:10.8px;">⚡ Fill Only</button>
          <button id="_av2_af_roll" style="background:#334155;color:#38BDF8;border:1px solid #38BDF8;border-radius:9px;padding:7px 8px;font-weight:800;font-size:10.8px;">🎲</button>
        </div>
        <div id="_av2_af_st" style="font-size:10px;color:#34D399;margin-top:4px;"></div>
      `;
      document.body.appendChild(bar);
      document.getElementById("_av2_af_x").onclick = () => { creatorActive = false; dismissedPath = location.pathname; bar.remove(); };
      document.getElementById("_av2_af_fill").onclick = () => { creatorActive = false; runCreatorStep(); };
      document.getElementById("_av2_af_auto").onclick = () => {
        creatorActive = !creatorActive;
        const b = document.getElementById("_av2_af_auto");
        b.textContent = creatorActive ? "⏹ Auto Running..." : "🚀 Auto Create (ON)";
        b.style.background = creatorActive ? "#EF4444" : "linear-gradient(135deg,#10B981,#059669)";
        if (creatorActive) runCreatorStep();
      };
      document.getElementById("_av2_af_roll").onclick = () => {
        curPersona = null;
        getPersona();
        updateInfo();
        runCreatorStep();
      };
    }
    function updateInfo() {
      const el = document.getElementById("_av2_af_info");
      if (el && curPersona) el.textContent = "👤 " + curPersona.full_name + " • @" + curPersona.username + " • 🔑 " + curPersona.password + " • 📅 " + (curPersona.dob || "1996");
    }
    updateInfo();
    if (creatorActive) runCreatorStep();
  }

  setInterval(renderCreatorBar, 1800);
  setTimeout(renderCreatorBar, 700);
})();
