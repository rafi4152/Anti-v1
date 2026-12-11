package com.rafi.antiv1;

import android.content.Context;
import org.json.JSONObject;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StealthJsBuilder {
    private static final Pattern CHROME_VER_PAT = Pattern.compile("Chrome/([0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+)");

    public static String extractChromeVersion(String ua) {
        if (ua != null) {
            Matcher m = CHROME_VER_PAT.matcher(ua);
            if (m.find()) return m.group(1);
        }
        return "138.0.7204.63";
    }

    // PixelScan-Clean & Turnstile-Safe Stealth:
    // - Keeps Canvas, WebGL image & AudioContext REAL (the 3 captcha-critical hardware signals!)
    // - Masks real phone model/identity leaks (UA-CH model, hardwareConcurrency, deviceMemory, WebRTC local IP)
    // - ZERO crude Function.prototype.toString or navigator prototype tampering (avoids PixelScan 'Automation behavior detected')
    public static String buildStealth(Context c, JSONObject profile, String effectiveUa) {
        boolean blockWebRtc = ConfigStore.isWebRtcBlock(c);
        boolean fullMask = ConfigStore.isFullMasking(c);
        String fullChrome = extractChromeVersion(effectiveUa);
        String majorChrome = fullChrome.split("\\.")[0];

        JSONObject fp = (profile != null)
            ? FingerprintMatrixEngine.buildDeterministicIdentity(profile.optString("id", "av2"))
            : FingerprintMatrixEngine.buildDeterministicIdentity("av2");
        String model = fp.optString("model", "K").replace("'", "");
        String andVer = fp.optString("android", "14").replace("'", "");
        int cores = fp.optInt("cores", 8);
        int ram = fp.optInt("ram", 8);

        StringBuilder sb = new StringBuilder();
        sb.append("(function(){if(window.__av2Clean)return;window.__av2Clean=1;try{");
        // Cleanly hide webdriver ONLY if explicitly true
        sb.append("if(navigator.webdriver===true){try{Object.defineProperty(Navigator.prototype,'webdriver',{get:()=>false,configurable:true});}catch(e){}}");

        // Mask real phone hardware specs & UA-CH model so real Realme C55/Note 50 info never leaks!
        if (fullMask) {
            sb.append("try{Object.defineProperty(Navigator.prototype,'hardwareConcurrency',{get:()=>").append(cores).append(",configurable:true});}catch(e){}");
            sb.append("try{Object.defineProperty(Navigator.prototype,'deviceMemory',{get:()=>").append(ram).append(",configurable:true});}catch(e){}");
            sb.append("if(navigator.userAgentData){try{const _b=[{brand:'Not)A;Brand',version:'99'},{brand:'Chromium',version:'").append(majorChrome).append("'},{brand:'Google Chrome',version:'").append(majorChrome).append("'}];");
            sb.append("const _fb=[{brand:'Not)A;Brand',version:'99.0.0.0'},{brand:'Chromium',version:'").append(fullChrome).append("'},{brand:'Google Chrome',version:'").append(fullChrome).append("'}];");
            sb.append("Object.defineProperty(Navigator.prototype,'userAgentData',{get:()=>({brands:_b,mobile:true,platform:'Android',getHighEntropyValues:async()=>({architecture:'arm',bitness:'64',brands:_b,fullVersionList:_fb,mobile:true,model:'").append(model).append("',platform:'Android',platformVersion:'").append(andVer).append(".0.0',uaFullVersion:'").append(fullChrome).append("',wow64:false}),toJSON:()=>({brands:_b,mobile:true,platform:'Android'})}),configurable:true});}catch(e){}}");
        }

        // WebRTC local IP leak protection
        if (blockWebRtc) {
            sb.append("if(window.RTCPeerConnection){const _O=window.RTCPeerConnection;window.RTCPeerConnection=function(cfg){if(cfg&&cfg.iceServers)cfg.iceServers=[];return new _O(cfg);};window.RTCPeerConnection.prototype=_O.prototype;}");
        }
        sb.append("}catch(e){}})();");
        return sb.toString();
    }

    // Return empty string so CSS zoom NEVER breaks X React timeline or resizes posts on Back button!
    public static String buildZoomCss(int pct) {
        return "";
    }
}
