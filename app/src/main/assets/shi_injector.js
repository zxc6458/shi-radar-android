(() => {
  if (window.__shiMobileHudLoaded) return;
  const host = location.hostname || "";
  let platform = "";
  if (host.includes("douyin.com")) platform = "douyin";
  else if (host.includes("xiaoheihe.cn")) platform = "xiaoheihe";
  else if (host.includes("tieba.baidu.com")) platform = "tieba";
  else if (host.includes("bilibili.com")) platform = "bilibili";
  if (!platform) return;
  window.__shiMobileHudLoaded = true;

  const clean = (s) => String(s || "").replace(/\s+/g, " ").trim();

  function extractSnapshot() {
    let contentType = platform === "douyin" || platform === "bilibili" ? "video" : "gallery";
    let title = "";
    let author = "";

    if (platform === "douyin") {
      contentType = location.pathname.includes("/note/") ? "gallery" : "video";
      title = clean(
        document.querySelector('[data-e2e="video-desc"]')?.innerText ||
          document.querySelector("h1")?.innerText ||
          document.querySelector('meta[property="og:title"]')?.content ||
          document.title
      );
      author = clean(document.querySelector('[data-e2e="video-author-name"]')?.innerText || "");
    } else if (platform === "xiaoheihe") {
      title = clean(
        document.querySelector("h1")?.innerText ||
          document.querySelector('[class*="post-title"]')?.innerText ||
          document.title
      );
      author = clean(document.querySelector('[class*="user-name"], [class*="author"]')?.innerText || "");
    } else if (platform === "tieba") {
      title = clean(
        document.querySelector(".core_title_txt")?.innerText ||
          document.querySelector("h1")?.innerText ||
          document.title
      );
      author = clean(document.querySelector(".p_author_name")?.innerText || "");
    } else {
      contentType = location.pathname.includes("/opus/") || host.includes("t.bilibili.com") ? "gallery" : "video";
      title = clean(
        document.querySelector("h1.video-title")?.innerText ||
          document.querySelector("h1")?.innerText ||
          document.title
      );
      author = clean(document.querySelector(".up-name")?.innerText || "");
    }

    const sels = {
      douyin: [
        '[data-e2e="comment-item"] [class*="comment"] span',
        '[data-e2e="comment-item"] p',
        ".comment-mainContent",
        '[data-e2e="comment-item"]',
      ],
      xiaoheihe: [
        '[class*="comment-content"]',
        '[class*="reply-content"]',
        ".hb-cpt__comment-text",
        '[class*="comment-item"] p',
      ],
      tieba: [".d_post_content", ".list_item_top .content"],
      bilibili: [".reply-content", ".root-reply-container .reply-info span", "#content .text", ".comm-content"],
    };

    const comments = [];
    const seen = new Set();
    for (const sel of sels[platform] || []) {
      for (const el of document.querySelectorAll(sel)) {
        const txt = clean(el.innerText);
        if (txt.length < 2 || txt.length > 260) continue;
        if (/^(回复|展开|收起|点赞|评论|分享|收藏|\d+小时前|\d+分钟前|刚刚)$/.test(txt)) continue;
        if (seen.has(txt)) continue;
        seen.add(txt);
        const hasAt =
          txt.includes("@") ||
          Boolean(el.querySelector?.('a[href*="user"], [class*="at"], [class*="mention"]'));
        comments.push({ text: txt, has_mention: hasAt });
        if (comments.length >= 35) break;
      }
      if (comments.length >= 8) break;
    }

    const media = [];
    const seenImg = new Set();
    const og = document.querySelector('meta[property="og:image"]')?.content || "";
    if (og) {
      media.push({ type: "image", url: og });
      seenImg.add(og);
    }
    if (contentType === "gallery") {
      for (const img of document.querySelectorAll("img")) {
        const r = img.getBoundingClientRect();
        if (r.width < 140 || r.height < 100) continue;
        const src = img.currentSrc || img.src || "";
        if (!src || src.startsWith("data:") || seenImg.has(src)) continue;
        if (/avatar|icon|emoji|logo|badge/i.test(src)) continue;
        seenImg.add(src);
        media.push({ type: "image", url: src });
        if (media.length >= 9) break;
      }
    }

    const cover =
      (platform === "douyin" && document.querySelector("video")?.poster) || (media[0]?.url || "");

    return {
      platform,
      content_type: contentType,
      title: (title || location.href).slice(0, 220),
      author: author.slice(0, 60),
      url: location.href,
      cover_url: cover,
      media: contentType === "gallery" ? media : [],
      comments,
    };
  }

  function quickRate(comments) {
    if (!comments.length) return 0;
    const hit = comments.filter((c) => c.has_mention || c.text.includes("@")).length;
    return Math.round((hit / comments.length) * 100);
  }

  function mount() {
    if (!document.body || document.getElementById("shi-mobile-hud-root")) return;
    const wrap = document.createElement("div");
    wrap.id = "shi-mobile-hud-root";
    const sh = wrap.attachShadow({ mode: "open" });
    sh.innerHTML = `
      <style>
        .pill {
          position: fixed; right: 10px; bottom: 72px; z-index: 2147483647;
          width: 210px; padding: 9px 10px; border-radius: 13px;
          background: rgba(11, 14, 20, 0.92); color: #f1f5f9;
          border: 1px solid rgba(245, 158, 11, 0.55);
          box-shadow: 0 8px 24px rgba(0,0,0,0.45);
          font-family: system-ui, sans-serif; font-size: 11.5px;
        }
        .pill.mini { width: auto; padding: 7px 11px; }
        .head { display:flex; justify-content:space-between; align-items:center; font-weight:800; color:#fbbf24; }
        .line { color:#cbd5e1; margin-top:4px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
        .btns { display:grid; grid-template-columns:1fr 1fr; gap:5px; margin-top:7px; }
        button {
          border: 1px solid rgba(148,163,184,0.35); background: #1e293b; color: #e2e8f0;
          border-radius: 7px; padding: 5px 4px; font-size: 11px; font-weight: 700;
        }
        button.on { background: rgba(16,185,129,0.25); border-color: #34d399; color: #6ee7b7; }
        button.warn { background: rgba(244,63,94,0.25); border-color: #fb7185; color: #fecdd3; }
        button.primary { grid-column: 1 / -1; background: linear-gradient(135deg,#f59e0b,#ea580c); border:0; color:#fff; }
      </style>
      <div class="pill" id="box">
        <div class="head"><span id="hdr">📡 ${platform}</span><span id="tog" style="padding-left:8px;color:#94a3b8;">—</span></div>
        <div id="body">
          <div class="line" id="info">检测评论中…</div>
          <div class="line" id="st" style="color:#94a3b8;">自动监听已开启</div>
          <div class="btns">
            <button id="watchBtn" class="on">监听:开</button>
            <button id="scrollBtn">自动刷</button>
            <button id="sendBtn" class="primary">强投当前页</button>
          </div>
        </div>
      </div>
    `;
    document.body.appendChild(wrap);

    const box = sh.getElementById("box");
    const bodyEl = sh.getElementById("body");
    const infoEl = sh.getElementById("info");
    const stEl = sh.getElementById("st");
    const watchBtn = sh.getElementById("watchBtn");
    const scrollBtn = sh.getElementById("scrollBtn");

    let mini = false;
    let autoWatch = true;
    let autoScroll = false;
    let scrollTimer = null;
    const seen = new Map();

    sh.getElementById("tog").addEventListener("click", () => {
      mini = !mini;
      bodyEl.style.display = mini ? "none" : "block";
      box.classList.toggle("mini", mini);
      sh.getElementById("tog").textContent = mini ? "+" : "—";
    });

    function submit(force) {
      if (!window.ShiNative || typeof window.ShiNative.submitItem !== "function") {
        stEl.textContent = "等待原生桥接…";
        return;
      }
      const snap = extractSnapshot();
      const rate = quickRate(snap.comments);
      infoEl.textContent = `评论 ${snap.comments.length} 条 · @率 ${rate}%`;
      if (!force && snap.comments.length < 3) return;
      const key = snap.url.split("#")[0];
      const prev = seen.get(key);
      if (!force && prev !== undefined && snap.comments.length <= prev + 2) return;
      seen.set(key, snap.comments.length);

      try {
        const res = JSON.parse(window.ShiNative.submitItem(JSON.stringify(snap), Boolean(force)));
        if (res.saved) {
          stEl.textContent = `✅ 入库 ${res.flavor_label || ""} @${Math.round((res.mention_rate || 0) * 100)}%`;
        } else if (res.reason === "spam") {
          stEl.textContent = "跳过抽奖/噪音";
        } else {
          stEl.textContent = `跳过 @${Math.round((res.mention_rate || 0) * 100)}%`;
        }
      } catch (e) {
        stEl.textContent = "提交失败";
      }
    }

    watchBtn.addEventListener("click", () => {
      autoWatch = !autoWatch;
      watchBtn.textContent = autoWatch ? "监听:开" : "监听:关";
      watchBtn.className = autoWatch ? "on" : "";
    });

    scrollBtn.addEventListener("click", () => {
      autoScroll = !autoScroll;
      scrollBtn.textContent = autoScroll ? "停刷" : "自动刷";
      scrollBtn.className = autoScroll ? "warn" : "";
      if (scrollTimer) {
        clearInterval(scrollTimer);
        scrollTimer = null;
      }
      if (autoScroll) {
        scrollTimer = setInterval(() => {
          if (platform === "douyin") {
            const btn =
              document.querySelector('[data-e2e="feed-comment-icon"]') ||
              document.querySelector('[data-e2e="video-comment"]');
            if (btn && document.querySelectorAll('[data-e2e="comment-item"]').length < 2) btn.click();
          }
          submit(false);
          setTimeout(() => {
            if (!autoScroll) return;
            if (platform === "douyin") {
              window.dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowDown", keyCode: 40, bubbles: true }));
            } else {
              window.scrollBy({ top: Math.round(window.innerHeight * 0.8), behavior: "smooth" });
            }
          }, 700);
        }, 5000);
      }
    });

    sh.getElementById("sendBtn").addEventListener("click", () => submit(true));

    setInterval(() => {
      const snap = extractSnapshot();
      infoEl.textContent = `评论 ${snap.comments.length} 条 · @率 ${quickRate(snap.comments)}%`;
      if (autoWatch && snap.comments.length >= 3) submit(false);
    }, 2600);
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", mount, { once: true });
  } else {
    mount();
  }
})();
