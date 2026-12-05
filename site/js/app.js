/* 全站交互：语言切换、主题与深浅、滚动渐显、章节高亮、视差 */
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

  var dict = (window.__I18N__ && window.__I18N__.en) || {};
  var missing = [];
  var lang = root.dataset.lang === 'en' ? 'en' : 'zh';

  /* ===== 语言 ===== */

  var textNodes = Array.prototype.map.call(document.querySelectorAll('[data-i18n]'), function (el) {
    return { el: el, key: el.dataset.i18n, zh: el.textContent };
  });

  var attrNodes = Array.prototype.map.call(document.querySelectorAll('[data-i18n-attr]'), function (el) {
    var pairs = el.dataset.i18nAttr.split(',').map(function (item) {
      var parts = item.split(':');
      var attr = parts[0].trim();
      return { attr: attr, key: parts[1].trim(), zh: el.getAttribute(attr) };
    });
    return { el: el, pairs: pairs };
  });

  var langToggle = document.getElementById('lang-toggle');

  function translate(key) {
    if (lang !== 'en') return null;
    var value = dict[key];
    if (!value && missing.indexOf(key) === -1) missing.push(key);
    return value || null;
  }

  function applyLang(next) {
    lang = next === 'en' ? 'en' : 'zh';
    root.lang = lang === 'en' ? 'en' : 'zh-CN';
    root.dataset.lang = lang;

    textNodes.forEach(function (node) {
      node.el.textContent = (lang === 'en' && dict[node.key]) || node.zh;
    });
    attrNodes.forEach(function (node) {
      node.pairs.forEach(function (pair) {
        var value = (lang === 'en' && dict[pair.key]) || pair.zh;
        if (value !== null) node.el.setAttribute(pair.attr, value);
      });
    });

    if (langToggle) {
      langToggle.textContent = lang === 'en' ? '中' : 'EN';
      langToggle.setAttribute('aria-label', lang === 'en' ? '切换到中文' : 'Switch to English');
    }

    store.set('classpp.lang', lang);
    emit('lang', lang);
  }

  function t(key, zh) {
    return translate(key) || zh;
  }

  /* ===== 主题与强调色 ===== */

  var probe = document.createElement('span');
  probe.setAttribute('aria-hidden', 'true');
  probe.style.cssText = 'position:absolute;width:0;height:0;opacity:0;pointer-events:none';
  document.body.appendChild(probe);

  function toHex(value) {
    var match = value.match(/rgba?\(([^)]+)\)/);
    if (!match) return value;
    var parts = match[1].split(',').map(function (part) {
      return parseFloat(part);
    });
    var hex = parts.slice(0, 3).map(function (channel) {
      return ('0' + Math.round(channel).toString(16)).slice(-2);
    });
    return '#' + hex.join('').toUpperCase();
  }

  function resolve(name) {
    probe.style.color = 'var(' + name + ')';
    return toHex(window.getComputedStyle(probe).color);
  }

  function rawValue(name) {
    return window.getComputedStyle(root).getPropertyValue(name).trim();
  }

  function updateMeta() {
    var meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', resolve('--background'));
  }

  function currentTheme() {
    if (root.dataset.theme) return root.dataset.theme;
    return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  }

  function setTheme(mode) {
    if (mode === 'light' || mode === 'dark') root.dataset.theme = mode;
    else delete root.dataset.theme;
    store.set('classpp.theme', mode || 'system');
    updateMeta();
    emit('theme', mode || 'system');
  }

  function setAccent(name) {
    if (name && name !== 'blue') root.dataset.accent = name;
    else delete root.dataset.accent;
    store.set('classpp.accent', name || 'blue');
    updateMeta();
    emit('accent', name || 'blue');
  }

  function emit(kind, value) {
    document.dispatchEvent(new CustomEvent('classpp:' + kind, { detail: value }));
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
      { threshold: 0.15, rootMargin: '0px 0px -8% 0px' }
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

  /* ===== 视差 ===== */

  var parallaxEls = Array.prototype.slice.call(document.querySelectorAll('[data-parallax]'));
  var reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  var coarsePointer = window.matchMedia('(hover: none)');
  var ticking = false;

  function updateParallax() {
    ticking = false;
    var disabled = reduceMotion.matches || coarsePointer.matches || window.innerWidth < 768;
    var viewport = window.innerHeight;
    parallaxEls.forEach(function (el) {
      if (disabled) {
        el.style.transform = '';
        return;
      }
      var amount = parseFloat(el.dataset.parallax) || 0;
      var rect = el.getBoundingClientRect();
      var progress = (viewport - rect.top) / (viewport + rect.height);
      progress = Math.min(Math.max(progress, 0), 1);
      el.style.transform = 'translate3d(0,' + (progress * amount).toFixed(1) + 'px,0)';
    });
  }

  function requestParallax() {
    if (ticking) return;
    ticking = true;
    window.requestAnimationFrame(updateParallax);
  }

  window.addEventListener('scroll', requestParallax, { passive: true });
  window.addEventListener('resize', requestParallax);

  /* ===== 顶栏按钮 ===== */

  var themeToggle = document.getElementById('theme-toggle');

  if (themeToggle) {
    themeToggle.addEventListener('click', function () {
      setTheme(currentTheme() === 'dark' ? 'light' : 'dark');
    });
  }

  if (langToggle) {
    langToggle.addEventListener('click', function () {
      applyLang(lang === 'en' ? 'zh' : 'en');
    });
  }

  var schemeQuery = window.matchMedia('(prefers-color-scheme: dark)');
  if (schemeQuery.addEventListener) schemeQuery.addEventListener('change', updateMeta);

  /* ===== 初始化 ===== */

  applyLang(lang);
  updateMeta();
  updateParallax();

  window.Classpp = {
    setTheme: setTheme,
    setAccent: setAccent,
    setLang: applyLang,
    currentTheme: currentTheme,
    resolve: resolve,
    rawValue: rawValue,
    t: t,
    on: function (kind, handler) {
      document.addEventListener('classpp:' + kind, function (event) {
        handler(event.detail);
      });
    },
    missingKeys: missing
  };
})();
