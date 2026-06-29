(function () {
  var STORAGE_KEY = "ims-theme";
  var root = document.documentElement;
  var media = window.matchMedia("(prefers-color-scheme: dark)");

  function getSystemTheme() {
    return media.matches ? "dark" : "light";
  }

  function getStoredTheme() {
    try {
      return localStorage.getItem(STORAGE_KEY);
    } catch (e) {
      return null;
    }
  }

  function setStoredTheme(theme) {
    try {
      localStorage.setItem(STORAGE_KEY, theme);
    } catch (e) {
      // ignore storage errors
    }
  }

  function applyTheme(theme) {
    root.setAttribute("data-theme", theme);
  }

  function resolveTheme() {
    var stored = getStoredTheme();
    if (stored === "light" || stored === "dark") {
      return stored;
    }
    return getSystemTheme();
  }

  function iconFor(theme) {
    return theme === "dark" ? "light_mode" : "dark_mode";
  }

  function createToggle() {
    var btn = document.createElement("button");
    btn.type = "button";
    btn.className = "theme-toggle";
    btn.setAttribute("aria-label", "テーマ切替");
    btn.title = "テーマ切替";

    var icon = document.createElement("span");
    icon.className = "material-icons";
    icon.textContent = iconFor(resolveTheme());
    btn.appendChild(icon);

    btn.addEventListener("click", function () {
      var next = resolveTheme() === "dark" ? "light" : "dark";
      setStoredTheme(next);
      applyTheme(next);
      icon.textContent = iconFor(next);
    });

    document.body.appendChild(btn);
  }

  media.addEventListener("change", function () {
    var stored = getStoredTheme();
    if (stored !== "light" && stored !== "dark") {
      applyTheme(getSystemTheme());
      var icon = document.querySelector(".theme-toggle .material-icons");
      if (icon) {
        icon.textContent = iconFor(resolveTheme());
      }
    }
  });

  applyTheme(resolveTheme());
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", createToggle);
  } else {
    createToggle();
  }
})();
