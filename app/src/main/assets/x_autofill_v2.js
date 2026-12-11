(function() {
  if (window.__av2AfInit) return;
  window.__av2AfInit = 1;

  function isTargetRoute() {
    const p = (location.pathname || "").toLowerCase();
    return p.includes("/i/flow/") || p.includes("/i/jf/") || p.includes("signup") || p.includes("setup_profile") || p.includes("/settings/profile");
  }
  function isEditOrSetupRoute() {
    const p = (location.pathname || "").toLowerCase();
    return p.includes("setup_profile") || p.includes("/settings/profile");
  }
  function isVisible(el) {
    if (!el || el.disabled || el.readOnly) return false;
    const r = el.getBoundingClientRect();
    return r.width > 20 && r.height > 12 && getComputedStyle(el).visibility !== "hidden" && getComputedStyle(el).display !== "none";
  }
  function getFieldLabel(el) {
    const lbl = el.closest ? el.closest("label") : null;
    return ((el.getAttribute("aria-label") || "") + " " + (el.getAttribute("placeholder") || "") + " " + (lbl ? lbl.innerText : "")).toLowerCase();
  }
  function findVisibleStepInputs() {
    const allInputs = [...document.querySelectorAll("input, textarea")].filter(isVisible);
    const allSelects = [...document.querySelectorAll("select")].filter(isVisible);
    let nameEl = null, userEl = null, passEl = null, bioEl = null, locEl = null, webEl = null;
    let dobMonth = null, dobDay = null, dobYear = null;
    const bodyLow = (document.body?.innerText || "").slice(0, 900).toLowerCase();
    const isUsernameScreen = bodyLow.includes("what should we call you") || bodyLow.includes("choose a username") || location.pathname.toLowerCase().includes("username");

    for (const el of allInputs) {
      const nm = (el.getAttribute("name") || "").toLowerCase();
      const ac = (el.getAttribute("autocomplete") || "").toLowerCase();
      const tp = (el.getAttribute("type") || "text").toLowerCase();
      const dt = (el.getAttribute("data-testid") || "").toLowerCase();
      const lb = getFieldLabel(el);
      if (nm.includes("email") || ac.includes("email") || tp === "email" || nm.includes("phone") || nm.includes("verif") || nm.includes("code") || tp === "tel" || lb.includes("email") || lb.includes("phone")) continue;
      if (tp === "password" || nm.includes("password") || lb.includes("password")) passEl = el;
      else if (el.tagName === "TEXTAREA" || nm.includes("description") || dt.includes("bio") || lb.includes("bio")) bioEl = el;
      else if (nm === "location" || lb.includes("location")) locEl = el;
      else if (tp === "url" || nm === "url" || lb.includes("website")) webEl = el;
      else if (nm === "username" || ac === "username" || lb.includes("username") || (isUsernameScreen && (nm === "text" || tp === "text"))) userEl = el;
      else if (nm === "name" || nm === "displayname" || ac === "name" || (lb.includes("name") && !lb.includes("username"))) nameEl = el;
    }
    for (const sel of allSelects) {
      const al = ((sel.getAttribute("aria-label") || "") + " " + (sel.id || "") + " " + getFieldLabel(sel)).toLowerCase();
      if (al.includes("month")) dobMonth = sel;
      else if (al.includes("day")) dobDay = sel;
      else if (al.includes("year")) dobYear = sel;
    }
    if (!dobMonth && !dobDay && !dobYear && allSelects.length >= 3) { dobMonth = allSelects[0]; dobDay = allSelects[1]; dobYear = allSelects[2]; }
    return { nameEl, userEl, passEl, bioEl, locEl, webEl, dobMonth, dobDay, dobYear };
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
  function setReactSelect(sel, targetVal) {
    if (!sel || targetVal == null) return false;
    try {
      const strVal = String(targetVal);
      const match = [...sel.options].find(o => o.value === strVal || o.text.trim().toLowerCase() === strVal.toLowerCase());
      if (!match) return false;
      const desc = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value");
      sel.focus();
      if (desc && desc.set) desc.set.call(sel, match.value); else sel.value = match.value;
      sel.dispatchEvent(new Event("input", { bubbles: true }));
      sel.dispatchEvent(new Event("change", { bubbles: true }));
      return true;
    } catch (e) { return false; }
  }
  function parseDobParts(dobStr) {
    const months = ["jan","feb","mar","apr","may","jun","jul","aug","sep","oct","nov","dec"];
    let m = 1 + Math.floor(Math.random() * 12), d = 1 + Math.floor(Math.random() * 27), y = 1994 + Math.floor(Math.random() * 9);
    if (dobStr && typeof dobStr === "string") {
      const mt = dobStr.match(/([A-Za-z]{3})[a-z]*\s+(\d{1,2}),?\s+(\d{4})/);
      if (mt) {
        const mi = months.indexOf(mt[1].toLowerCase());
        if (mi >= 0) m = mi + 1;
        d = Math.min(28, Math.max(1, parseInt(mt[2], 10)));
        y = Math.min(2003, Math.max(1990, parseInt(mt[3], 10)));
      }
    }
    return { m, d, y };
  }

  let lastFallbackMs = 0;
  function watchSetupProfileError() {
    try {
      if (!isEditOrSetupRoute()) return;
      const now = Date.now();
      if (now - lastFallbackMs < 2600) return;
      const txt = (document.body?.innerText || "").slice(0, 1200).toLowerCase();
      const hasErr = txt.includes("something went wrong") || txt.includes("try reloading") || txt.includes("oops, something went wrong") || txt.includes("this page is down");
      const hasForm = Boolean(document.querySelector('input[name="displayName"], textarea[name="description"], input[name="location"]'));
      if (hasForm) { sessionStorage.removeItem("_av2_sp_tries"); return; }
      if (hasErr) {
        lastFallbackMs = now;
        const tries = parseInt(sessionStorage.getItem("_av2_sp_tries") || "0", 10);
        if (tries === 0) { sessionStorage.setItem("_av2_sp_tries", "1"); location.replace("https://mobile.x.com/settings/profile"); }
        else if (tries === 1) { sessionStorage.setItem("_av2_sp_tries", "2"); location.replace("https://x.com/settings/profile"); }
        else if (tries === 2) {
          sessionStorage.setItem("_av2_sp_tries", "3");
          const retryBtn = [...document.querySelectorAll('button,[role="button"]')].find(b => /retry|try again/i.test(b.innerText || ""));
          if (retryBtn) retryBtn.click(); else location.reload();
        }
      }
    } catch (e) {}
  }

  let curPersona = null, dismissedStepKey = "", autoFilledStepKey = "";
  function fetchPersonaFromNative() {
    try {
      if (window.B40Bridge && window.B40Bridge.getFreshPersonaJson) {
        const raw = window.B40Bridge.getFreshPersonaJson();
        if (raw) return JSON.parse(raw);
      }
    } catch (e) {}
    const rnd = Math.floor(100 + Math.random() * 899);
    return { full_name: "Elena Vega", username: "elena_v" + rnd, password: "El#" + (10000 + rnd * 13) + "v!", dob: "May 18, 1996", city: "New York, USA", bio: "Visual curator & design fan", website: "https://linktr.ee/elena_v" + rnd };
  }
  function mutateUsername() {
    if (!curPersona) curPersona = fetchPersonaFromNative();
    const base = (curPersona.username || "user_v2").replace(/[_-]?\d+$/, "").slice(0, 8);
    curPersona.username = base + "_" + Math.floor(100 + Math.random() * 899);
    return curPersona;
  }
  function fillActiveStepAndSave(p) {
    if (!p) return;
    const f = findVisibleStepInputs();
    let count = 0;
    if (f.nameEl && setReactVal(f.nameEl, p.full_name)) count++;
    if (f.userEl && setReactVal(f.userEl, p.username)) count++;
    if (f.passEl && setReactVal(f.passEl, p.password)) count++;
    if (f.bioEl  && setReactVal(f.bioEl,  p.bio)) count++;
    if (f.locEl  && setReactVal(f.locEl,  p.city || "New York, USA")) count++;
    if (f.webEl  && setReactVal(f.webEl,  p.website)) count++;
    if (f.dobMonth || f.dobDay || f.dobYear) {
      const dob = parseDobParts(p.dob);
      if (f.dobMonth && setReactSelect(f.dobMonth, dob.m)) count++;
      if (f.dobDay   && setReactSelect(f.dobDay,   dob.d)) count++;
      if (f.dobYear  && setReactSelect(f.dobYear,  dob.y)) count++;
    }
    if (count > 0 && window.B40Bridge && window.B40Bridge.savePersonaCreds) {
      window.B40Bridge.savePersonaCreds(f.nameEl ? (p.full_name || "") : "", f.userEl ? (p.username || "") : "", f.passEl ? (p.password || "") : "", f.bioEl ? (p.bio || "") : "");
    }
    const st = document.getElementById("_av2_af_st");
    if (st) st.textContent = count > 0 ? ("✅ বসে সেভ হয়েছে (" + count + " ফিল্ড • Location/Bio সহ)") : "⚠️ এই স্ক্রিনে ইনপুট নেই";
  }
  function renderPopup() {
    if (document.hidden) return;
    watchSetupProfileError();
    if (!isTargetRoute()) { const old = document.getElementById("_av2_af_bar"); if (old) old.remove(); return; }
    const f = findVisibleStepInputs();
    const hasDob = Boolean(f.dobMonth || f.dobDay || f.dobYear);
    const stepKey = location.pathname + "|" + [!!f.nameEl, !!f.userEl, !!f.passEl, !!f.bioEl, !!f.locEl, !!f.webEl, hasDob].join("");
    if (!(f.nameEl || f.userEl || f.passEl || f.bioEl || f.locEl || f.webEl || hasDob)) { const old = document.getElementById("_av2_af_bar"); if (old) old.remove(); return; }
    if (dismissedStepKey === stepKey) return;
    if (!curPersona) curPersona = fetchPersonaFromNative();
    try {
      if (window.B40Bridge && window.B40Bridge.isAutoPersonaFillEnabled && window.B40Bridge.isAutoPersonaFillEnabled()) {
        if (autoFilledStepKey !== stepKey) { autoFilledStepKey = stepKey; setTimeout(() => fillActiveStepAndSave(curPersona), 450); }
      }
    } catch (e) {}
    let bar = document.getElementById("_av2_af_bar");
    if (!bar) {
      bar = document.createElement("div"); bar.id = "_av2_af_bar";
      bar.style.cssText = "position:fixed;left:10px;right:10px;bottom:10px;z-index:2147483647;background:rgba(15,20,38,0.86);color:#F8FAFC;border:1.5px solid #00F5D4;border-radius:14px;padding:8px 10px;box-shadow:0 8px 24px rgba(0,0,0,0.8);font-family:system-ui,sans-serif;font-size:11px;backdrop-filter:blur(6px);";
      bar.innerHTML = `<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px;"><b style="color:#00F5D4;font-size:11px;">🧬 Smart Setup & Profile Autofill</b><span id="_av2_af_x" style="color:#FB7185;font-weight:900;cursor:pointer;padding:1px 6px;">✕</span></div><div id="_av2_af_info" style="font-size:10.5px;color:#E2E8F0;margin-bottom:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;"></div><div style="display:flex;gap:5px;"><button id="_av2_af_go" style="flex:1.2;background:#10B981;color:#fff;border:0;border-radius:8px;padding:6px 5px;font-weight:900;font-size:10.5px;">⚡ বসাও</button><button id="_av2_af_user" style="flex:1;background:#0EA5E9;color:#fff;border:0;border-radius:8px;padding:6px 5px;font-weight:800;font-size:10.5px;">🎲 @User</button><button id="_av2_af_roll" style="flex:0.8;background:#334155;color:#F6C95E;border:1px solid #F6C95E;border-radius:8px;padding:6px 4px;font-weight:800;font-size:10px;">🔄 New</button></div><div id="_av2_af_st" style="font-size:9.8px;color:#38BDF8;margin-top:4px;"></div>`;
      document.body.appendChild(bar);
      document.getElementById("_av2_af_x").onclick = () => { dismissedStepKey = stepKey; bar.remove(); };
      document.getElementById("_av2_af_go").onclick = () => fillActiveStepAndSave(curPersona);
      document.getElementById("_av2_af_user").onclick = () => { mutateUsername(); updateInfo(); fillActiveStepAndSave(curPersona); };
      document.getElementById("_av2_af_roll").onclick = () => { curPersona = fetchPersonaFromNative(); updateInfo(); fillActiveStepAndSave(curPersona); };
    }
    function updateInfo() {
      const info = document.getElementById("_av2_af_info");
      if (info && curPersona) info.textContent = "👤 " + curPersona.full_name + " • 📍 " + (curPersona.city || "USA") + " • @" + curPersona.username;
    }
    updateInfo();
  }
  window.__av2AfTick = renderPopup;
  setInterval(renderPopup, 1600);
  setTimeout(renderPopup, 500);
})();
