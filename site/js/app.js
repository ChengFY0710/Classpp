/* 全站交互：语言、主题色与深浅、滚动渐显、章节高亮、移动端菜单 */
(function () {
  'use strict';

  var root = document.documentElement;

  var store = {
    get: function (key) {
      try {
        return window.localStorage.getItem(key);
      } catch (error) {
        return null;
      }
    },
    set: function (key, value) {
      try {
        window.localStorage.setItem(key, value);
      } catch (error) {
        /* file:// 下 localStorage 可能不可用，忽略即可 */
      }
    }
  };

  /* ===== 语言 ===== */

  var dict = (window.__I18N__ && window.__I18N__.en) || {};
  var lang = root.dataset.lang === 'en' ? 'en' : 'zh';

  var textNodes = Array.prototype.map.call(document.querySelectorAll('[data-i18n]'), function (el) {
    return { el: el, key: el.dataset.i18n, zh: el.textContent };
  });

  var attrNodes = Array.prototype.map.call(document.querySelectorAll('[data-i18n-attr]'), function (el) {
    return el.dataset.i18nAttr.split(',').map(function (item) {
      var parts = item.split(':');
      var attr = parts[0].trim();
      return { el: el, attr: attr, key: parts[1].trim(), zh: el.getAttribute(attr) };
    });
  }).reduce(function (all, pairs) {
    return all.concat(pairs);
  }, []);

  var langToggle = document.getElementById('lang-toggle');

  function applyLang(next) {
    lang = next === 'en' ? 'en' : 'zh';
    root.lang = lang === 'en' ? 'en' : 'zh-CN';
    root.dataset.lang = lang;

    textNodes.forEach(function (node) {
      node.el.textContent = (lang === 'en' && dict[node.key]) || node.zh;
    });
    attrNodes.forEach(function (pair) {
      var value = (lang === 'en' && dict[pair.key]) || pair.zh;
      if (value !== null) pair.el.setAttribute(pair.attr, value);
    });

    if (langToggle) {
      langToggle.textContent = lang === 'en' ? '中' : 'EN';
      langToggle.setAttribute('aria-label', lang === 'en' ? '切换到中文' : 'Switch to English');
    }

    store.set('classpp.lang', lang);
  }

  /* ===== 主题色与深浅 ===== */

  var accentButtons = Array.prototype.slice.call(document.querySelectorAll('.swatches [data-accent]'));
  var modeButtons = Array.prototype.slice.call(document.querySelectorAll('[data-theme-choice]'));

  function currentTheme() {
    if (root.dataset.theme) return root.dataset.theme;
    return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  }

  function syncControls() {
    var accent = root.dataset.accent || 'blue';
    var mode = root.dataset.theme || 'system';

    accentButtons.forEach(function (button) {
      button.setAttribute('aria-checked', String(button.dataset.accent === accent));
    });
    modeButtons.forEach(function (button) {
      button.setAttribute('aria-checked', String(button.dataset.themeChoice === mode));
    });

    var meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', currentTheme() === 'dark' ? '#0F1114' : '#F2F4F6');
  }

  function setTheme(mode) {
    if (mode === 'light' || mode === 'dark') root.dataset.theme = mode;
    else delete root.dataset.theme;
    store.set('classpp.theme', mode || 'system');
    syncControls();
  }

  function setAccent(name) {
    if (name && name !== 'blue') root.dataset.accent = name;
    else delete root.dataset.accent;
    store.set('classpp.accent', name || 'blue');
    syncControls();
  }

  accentButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      setAccent(button.dataset.accent);
    });
  });

  modeButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      setTheme(button.dataset.themeChoice);
    });
  });

  var themeToggle = document.getElementById('theme-toggle');
  if (themeToggle) {
    themeToggle.addEventListener('click', function () {
      setTheme(currentTheme() === 'dark' ? 'light' : 'dark');
    });
  }

  var schemeQuery = window.matchMedia('(prefers-color-scheme: dark)');
  if (schemeQuery.addEventListener) schemeQuery.addEventListener('change', syncControls);

  if (langToggle) {
    langToggle.addEventListener('click', function () {
      applyLang(lang === 'en' ? 'zh' : 'en');
    });
  }

  /* ===== 滚动渐显 ===== */

  var revealEls = Array.prototype.slice.call(document.querySelectorAll('[data-reveal]'));

  if ('IntersectionObserver' in window) {
    var revealObserver = new IntersectionObserver(
      function (entries) {
        entries.forEach(function (entry) {
          if (!entry.isIntersecting) return;
          entry.target.classList.add('is-in');
          revealObserver.unobserve(entry.target);
        });
      },
      { threshold: 0.12, rootMargin: '0px 0px -6% 0px' }
    );
    revealEls.forEach(function (el) {
      revealObserver.observe(el);
    });
  } else {
    revealEls.forEach(function (el) {
      el.classList.add('is-in');
    });
  }

  /* ===== 章节高亮 ===== */

  var sections = Array.prototype.slice.call(document.querySelectorAll('main > section[id]'));
  var navLinks = Array.prototype.slice.call(document.querySelectorAll('.nav-links a'));
  var railLinks = Array.prototype.slice.call(document.querySelectorAll('.chapter-rail a'));

  function setActive(id) {
    navLinks.forEach(function (link) {
      if (link.getAttribute('href') === '#' + id) link.setAttribute('aria-current', 'true');
      else link.removeAttribute('aria-current');
    });
    railLinks.forEach(function (link) {
      if (link.dataset.rail === id) link.setAttribute('aria-current', 'true');
      else link.removeAttribute('aria-current');
    });
  }

  if ('IntersectionObserver' in window && sections.length) {
    var spy = new IntersectionObserver(
      function (entries) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting) setActive(entry.target.id);
        });
      },
      { rootMargin: '-45% 0px -45% 0px', threshold: 0 }
    );
    sections.forEach(function (section) {
      spy.observe(section);
    });
  }

  /* ===== 移动端菜单 ===== */

  var menuToggle = document.getElementById('menu-toggle');
  var siteNav = document.querySelector('.site-nav');

  function setMenu(open) {
    if (!siteNav || !menuToggle) return;
    siteNav.classList.toggle('is-open', open);
    menuToggle.setAttribute('aria-expanded', String(open));
  }

  if (menuToggle && siteNav) {
    menuToggle.addEventListener('click', function () {
      setMenu(!siteNav.classList.contains('is-open'));
    });

    Array.prototype.forEach.call(siteNav.querySelectorAll('.nav-links a'), function (link) {
      link.addEventListener('click', function () {
        setMenu(false);
      });
    });

    document.addEventListener('keydown', function (event) {
      if (event.key === 'Escape') setMenu(false);
    });

    document.addEventListener('click', function (event) {
      if (!siteNav.classList.contains('is-open')) return;
      if (!siteNav.contains(event.target)) setMenu(false);
    });
  }

  /* ===== 初始化 ===== */

  applyLang(lang);
  syncControls();
})();
