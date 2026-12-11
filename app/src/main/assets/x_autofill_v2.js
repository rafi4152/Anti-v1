(function() {
  if (window.__av2AfInit) return;
  window.__av2AfInit = 1;

  function isTargetRoute() {
    const p = (location.pathname || "").toLowerCase();
    return p.includes("/i/flow/") || p.includes("/i/jf/") || p.includes("signup") || p.includes("setup_profile") || p.includes("/settings/profile");
  }

  function isVisible(el) {
    if (!el || el.disabled || el.readOnly) return false;
    const r = el.getBoundingClientRect();
    return r.width > 20 && r.height > 12 && getComputedStyle(el).visibility !== "hidden" && getComputedStyle(el).display !== "none";
  }

  function findVisibleStepInputs() {
    const allInputs = [...document.querySelectorAll("input, textarea")].filter(isVisible);
    let nameEl = null, userEl = null, passEl = null, bioEl = null, webEl = null;
    const bodyLow = (document.body?.innerText || "").slice(0, 800).toLowerCase();
    const isUsernameScreen = bodyLow.includes("username") || bodyLow.includes("what should we call you") || location.pathname.toLowerCase().includes("username");

    for (const el of allInputs) {
      const nm = (el.getAttribute("name") || "").toLowerCase();
      const ac = (el.getAttribute("autocomplete") || "").toLowerCase();
      const tp = (el.getAttribute("type") || "text").toLowerCase();
      const dt = (el.getAttribute("data-testid") || "").toLowerCase();
      const ph = (el.getAttribute("placeholder") || "").toLowerCase();

      if (nm.includes("email") || ac.includes("email") || tp === "email" || nm.includes("phone") || nm.includes("verif") || nm.includes("code") || tp === "tel") {
        continue;
      }
      if (tp === "password" || nm.includes("password")) {
        passEl = el;
      } else if (el.tagName === "TEXTAREA" || nm.includes("description") || dt.includes("bio")) {
        bioEl = el;
      } else if (tp === "url" || nm === "url" || ph.includes("website")) {
        webEl = el;
      } else if (nm === "username" || ac === "username" || ph.includes("username") || (isUsernameScreen && (nm === "text" || tp === "text"))) {
        userEl = el;
      } else if (nm === "name" || nm === "displayname" || ac === "name") {
        nameEl = el;
      }
    }
    return { nameEl, userEl, passEl, bioEl, webEl };
  }

  function setReactVal(el, val) {
    if (!el || !val) return false;
    try {
      const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      const desc = Object.getOwnPropertyDescriptor(proto, "value");
      el.focus();
      if (desc && desc.set) desc.set.call(el, val);
      else el.value = val;
      el.dispatchEvent(new Event("input", { bubbles: true }));
      el.dispatchEvent(new Event("change", { bubbles: true }));
      return true;
    } catch (e) { return false; }
  }

  function watchSetupProfileError() {
    try {
      const p = (location.pathname || "").toLowerCase();
      if (!p.includes("setup_profile") && !p.includes("/settings/profile")) return;
      const txt = (document.body?.innerText || "").slice(0, 700).toLowerCase();
      if (txt.includes("something went wrong") || txt.includes("try reloading")) {
        const tries = parseInt(sessionStorage.getItem("_av2_sp_tries") || "0", 10);
        if (tries === 0) {
          sessionStorage.setItem("_av2_sp_tries", "1");
          location.replace("https://x.com/settings/profile");
        } else if (tries === 1) {
          sessionStorage.setItem("_av2_sp_tries", "2");
          location.replace("https://mobile.x.com/settings/profile");
        }
      } else if (document.querySelector('input[name="displayName"], textarea[name="description"]')) {
        sessionStorage.removeItem("_av2_sp_tries");
      }
    } catch (e) {}
  }

  let curPersona = null;
  let dismissedStepKey = "";
  let autoFilledStepKey = "";

  function fetchPersonaFromNative() {
    try {
      if (window.B40Bridge && window.B40Bridge.getFreshPersonaJson) {
        const raw = window.B40Bridge.getFreshPersonaJson();
        if (raw) return JSON.parse(raw);
      }
    } catch (e) {}
    const rnd = Math.floor(100 + Math.random() * 899);
    return { full_name: "Elena Vega", username: "elena_v" + rnd, password: "El#" + (10000 + rnd * 13) + "v!", bio: "Visual curator & design fan", website: "https://linktr.ee/elena_v" + rnd, lang: "ES" };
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
    if (f.webEl  && setReactVal(f.webEl,  p.website)) count++;

    if (count > 0 && window.B40Bridge && window.B40Bridge.savePersonaCreds) {
      window.B40Bridge.savePersonaCreds(
        f.nameEl ? (p.full_name || "") : "",
        f.userEl ? (p.username || "") : "",
        f.passEl ? (p.password || "") : "",
        f.bioEl  ? (p.bio || "") : ""
      );
    }
    const st = document.getElementById("_av2_af_st");
    if (st) st.textContent = count > 0 ? ("✅ এই স্টেপে বসে সেভ হয়েছে (" + count + " ফিল্ড)") : "⚠️ এই স্ক্রিনে বসানোর ইনপুট নেই";
  }

  function renderPopup() {
    watchSetupProfileError();
    if (!isTargetRoute()) {
      const old = document.getElementById("_av2_af_bar");
      if (old) old.remove();
      return;
    }
    const f = findVisibleStepInputs();
    const stepKey = location.pathname + "|" + [!!f.nameEl, !!f.userEl, !!f.passEl, !!f.bioEl, !!f.webEl].join("");
    const hasField = Boolean(f.nameEl || f.userEl || f.passEl || f.bioEl || f.webEl);
    if (!hasField) {
      const old = document.getElementById("_av2_af_bar");
      if (old) old.remove();
      return;
    }
    if (dismissedStepKey === stepKey) return;
    if (!curPersona) curPersona = fetchPersonaFromNative();

    try {
      if (window.B40Bridge && window.B40Bridge.isAutoPersonaFillEnabled && window.B40Bridge.isAutoPersonaFillEnabled()) {
        if (autoFilledStepKey !== stepKey) {
          autoFilledStepKey = stepKey;
          setTimeout(() => fillActiveStepAndSave(curPersona), 420);
        }
      }
    } catch (e) {}

    let bar = document.getElementById("_av2_af_bar");
    if (!bar) {
      bar = document.createElement("div");
      bar.id = "_av2_af_bar";
      bar.style.cssText = "position:fixed;left:10px;right:10px;bottom:10px;z-index:2147483647;background:rgba(15,20,38,0.88);color:#F8FAFC;border:1.5px solid #00F5D4;border-radius:14px;padding:8px 10px;box-shadow:0 8px 24px rgba(0,0,0,0.8);font-family:system-ui,sans-serif;font-size:11px;backdrop-filter:blur(6px);";
      bar.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px;">
          <b style="color:#00F5D4;font-size:11px;">🧬 Smart Step Autofill</b>
          <span id="_av2_af_x" style="color:#FB7185;font-weight:900;cursor:pointer;padding:1px 6px;">✕</span>
        </div>
        <div id="_av2_af_info" style="font-size:10.5px;color:#E2E8F0;margin-bottom:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;"></div>
        <div style="display:flex;gap:5px;">
          <button id="_av2_af_go" style="flex:1.2;background:#10B981;color:#fff;border:0;border-radius:8px;padding:6px 5px;font-weight:900;font-size:10.5px;">⚡ বসাও</button>
          <button id="_av2_af_user" style="flex:1;background:#0EA5E9;color:#fff;border:0;border-radius:8px;padding:6px 5px;font-weight:800;font-size:10.5px;">🎲 @User</button>
          <button id="_av2_af_roll" style="flex:0.8;background:#334155;color:#F6C95E;border:1px solid #F6C95E;border-radius:8px;padding:6px 4px;font-weight:800;font-size:10px;">🔄 New</button>
        </div>
        <div id="_av2_af_st" style="font-size:9.8px;color:#38BDF8;margin-top:4px;"></div>
      `;
      document.body.appendChild(bar);
      document.getElementById("_av2_af_x").onclick = () => { dismissedStepKey = stepKey; bar.remove(); };
      document.getElementById("_av2_af_go").onclick = () => fillActiveStepAndSave(curPersona);
      document.getElementById("_av2_af_user").onclick = () => { mutateUsername(); updateInfo(); fillActiveStepAndSave(curPersona); };
      document.getElementById("_av2_af_roll").onclick = () => { curPersona = fetchPersonaFromNative(); updateInfo(); fillActiveStepAndSave(curPersona); };
    }
    function updateInfo() {
      const info = document.getElementById("_av2_af_info");
      if (info && curPersona) info.textContent = "👤 " + curPersona.full_name + " • @" + curPersona.username + " • 🔑 " + curPersona.password;
    }
    updateInfo();
  }

  setInterval(renderPopup, 1400);
  setTimeout(renderPopup, 550);
})();
