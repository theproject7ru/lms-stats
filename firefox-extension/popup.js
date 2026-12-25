const api = typeof browser !== "undefined" ? browser : chrome;

const state = {
  refreshToken: null,
  accessToken: null,
  cookieHeader: null
};

const els = {
  statusBadge: document.getElementById("status-badge"),
  notWebNotice: document.getElementById("not-web-notice"),
  refreshSource: document.getElementById("refresh-source"),
  refreshPreview: document.getElementById("refresh-preview"),
  copyRefreshBtn: document.getElementById("copy-refresh-btn"),
  accessSource: document.getElementById("access-source"),
  accessPreview: document.getElementById("access-preview"),
  copyAccessBtn: document.getElementById("copy-access-btn"),
  cookiesCount: document.getElementById("cookies-count"),
  cookiesPreview: document.getElementById("cookies-preview"),
  copyCookiesBtn: document.getElementById("copy-cookies-btn"),
  refreshBtn: document.getElementById("refresh-btn")
};

function maskToken(value) {
  if (!value) return "Не найден";
  if (value.length <= 28) return value;
  return `${value.slice(0, 18)}...${value.slice(-10)} (${value.length} симв.)`;
}

function setBadge(text, kind) {
  els.statusBadge.textContent = text;
  els.statusBadge.className = `badge badge-${kind}`;
}

async function copyText(text, button, defaultLabel) {
  if (!text) return;
  try {
    await navigator.clipboard.writeText(text);
    button.textContent = "Скопировано!";
    button.classList.add("btn-copied");
    setTimeout(() => {
      button.textContent = defaultLabel;
      button.classList.remove("btn-copied");
    }, 1500);
  } catch (_) {
    button.textContent = "Ошибка копирования";
    setTimeout(() => {
      button.textContent = defaultLabel;
    }, 1500);
  }
}

function extractStorageTokensInPage() {
  const result = {
    refreshToken: null,
    refreshKey: null,
    accessToken: null,
    accessKey: null
  };

  function inspectStorage(storage, storageName) {
    try {
      const exactRefreshKeys = ["refresh-token", "refresh_token", "refreshToken"];
      for (const key of exactRefreshKeys) {
        const val = storage.getItem(key);
        if (val && val.length > 20 && !result.refreshToken) {
          result.refreshToken = val.replace(/^"|"$/g, "");
          result.refreshKey = `${storageName}.${key}`;
        }
      }

      const exactAccessKeys = ["access-token", "access_token", "accessToken"];
      for (const key of exactAccessKeys) {
        const val = storage.getItem(key);
        if (val && val.length > 20 && !result.accessToken) {
          result.accessToken = val.replace(/^"|"$/g, "");
          result.accessKey = `${storageName}.${key}`;
        }
      }

      for (let i = 0; i < storage.length; i++) {
        const key = storage.key(i);
        const raw = storage.getItem(key);
        if (!raw) continue;
        const val = raw.replace(/^"|"$/g, "");

        if (!result.refreshToken && val.startsWith("def") && val.length > 40) {
          result.refreshToken = val;
          result.refreshKey = `${storageName}.${key}`;
        } else if (!result.refreshToken && key.toLowerCase().includes("refresh") && val.length > 30) {
          result.refreshToken = val;
          result.refreshKey = `${storageName}.${key}`;
        }

        if (!result.accessToken && val.startsWith("eyJ") && val.split(".").length === 3) {
          if (!key.toLowerCase().includes("id_token") && !key.toLowerCase().includes("id-token")) {
            result.accessToken = val;
            result.accessKey = `${storageName}.${key}`;
          }
        }
      }
    } catch (_) {
      // Ignore inaccessible storage
    }
  }

  inspectStorage(window.localStorage, "localStorage");
  inspectStorage(window.sessionStorage, "sessionStorage");
  return result;
}

function getRootDomain(hostname) {
  const parts = hostname.split(".");
  if (parts.length <= 2) return hostname;
  return parts.slice(-2).join(".");
}

async function loadCookiesForTab(tabUrl) {
  try {
    const parsed = new URL(tabUrl);
    const rootDomain = getRootDomain(parsed.hostname);
    const cookies = await api.cookies.getAll({ domain: rootDomain });

    const seen = new Map();
    for (const c of cookies) {
      const id = `${c.domain}|${c.name}`;
      if (!seen.has(id)) {
        seen.set(id, c);
      }
    }

    const all = Array.from(seen.values());
    els.cookiesCount.textContent = `${all.length} шт.`;

    if (all.length === 0) {
      state.cookieHeader = null;
      els.cookiesPreview.textContent = "Cookies не найдены";
      els.cookiesPreview.classList.add("empty");
      els.copyCookiesBtn.disabled = true;
      return;
    }

    state.cookieHeader = all.map(c => `${c.name}=${c.value}`).join("; ");
    els.cookiesPreview.textContent = all
      .map(c => `${c.name} (${c.domain})`)
      .join("\n");
    els.cookiesPreview.classList.remove("empty");
    els.copyCookiesBtn.disabled = false;
  } catch (err) {
    els.cookiesPreview.textContent = `Не удалось прочитать cookies: ${err.message}`;
    els.cookiesPreview.classList.add("empty");
    els.copyCookiesBtn.disabled = true;
  }
}

async function loadAll() {
  setBadge("Проверка...", "neutral");

  let activeTab = null;
  try {
    const tabs = await api.tabs.query({ active: true, currentWindow: true });
    activeTab = tabs[0] || null;
  } catch (_) {
    activeTab = null;
  }

  const isHttpTab = Boolean(
    activeTab && activeTab.url && /^https?:\/\//i.test(activeTab.url)
  );

  if (!isHttpTab) {
    els.notWebNotice.classList.remove("hidden");
    setBadge("Нет вкладки", "warn");
    state.refreshToken = null;
    state.accessToken = null;
    state.cookieHeader = null;
    els.refreshPreview.textContent = "Откройте вкладку с авторизованным сайтом";
    els.refreshPreview.classList.add("empty");
    els.copyRefreshBtn.disabled = true;
    els.accessPreview.textContent = "Откройте вкладку с авторизованным сайтом";
    els.accessPreview.classList.add("empty");
    els.copyAccessBtn.disabled = true;
    els.cookiesCount.textContent = "0 шт.";
    els.cookiesPreview.textContent = "Cookies не найдены";
    els.cookiesPreview.classList.add("empty");
    els.copyCookiesBtn.disabled = true;
    return;
  }

  els.notWebNotice.classList.add("hidden");
  await loadCookiesForTab(activeTab.url);

  try {
    const results = await api.scripting.executeScript({
      target: { tabId: activeTab.id },
      func: extractStorageTokensInPage
    });

    const data = results && results[0] ? results[0].result : null;

    if (data && data.refreshToken) {
      state.refreshToken = data.refreshToken;
      els.refreshSource.textContent = data.refreshKey || "localStorage";
      els.refreshPreview.textContent = maskToken(data.refreshToken);
      els.refreshPreview.classList.remove("empty");
      els.copyRefreshBtn.disabled = false;
    } else {
      state.refreshToken = null;
      els.refreshSource.textContent = "не найден";
      els.refreshPreview.textContent = "Авторизуйтесь на сайте и нажмите «Обновить»";
      els.refreshPreview.classList.add("empty");
      els.copyRefreshBtn.disabled = true;
    }

    if (data && data.accessToken) {
      state.accessToken = data.accessToken;
      els.accessSource.textContent = data.accessKey || "localStorage";
      els.accessPreview.textContent = maskToken(data.accessToken);
      els.accessPreview.classList.remove("empty");
      els.copyAccessBtn.disabled = false;
    } else {
      state.accessToken = null;
      els.accessSource.textContent = "не найден";
      els.accessPreview.textContent = "Не найден";
      els.accessPreview.classList.add("empty");
      els.copyAccessBtn.disabled = true;
    }

    setBadge(state.refreshToken ? "Токен найден" : "Нет токена", state.refreshToken ? "ok" : "warn");
  } catch (err) {
    setBadge("Ошибка", "warn");
    els.refreshPreview.textContent = `Ошибка чтения страницы: ${err.message}`;
    els.refreshPreview.classList.add("empty");
    els.copyRefreshBtn.disabled = true;
  }
}

els.copyRefreshBtn.addEventListener("click", () =>
  copyText(state.refreshToken, els.copyRefreshBtn, "Скопировать Refresh Token")
);

els.copyAccessBtn.addEventListener("click", () =>
  copyText(state.accessToken, els.copyAccessBtn, "Скопировать Access Token")
);

els.copyCookiesBtn.addEventListener("click", () =>
  copyText(state.cookieHeader, els.copyCookiesBtn, "Скопировать Cookie-строку")
);

els.refreshBtn.addEventListener("click", loadAll);

loadAll();
