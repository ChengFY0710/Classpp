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

  /* ===== 横向展示区 ===== */

  var showcaseBands = Array.prototype.slice.call(document.querySelectorAll('.showcase'));
  var finePointer = window.matchMedia('(hover: hover) and (pointer: fine)');
  var reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

  showcaseBands.forEach(function (band) {
    var track = band.querySelector('.showcase-track');
    var spacer = band.nextElementSibling;
    var buttons = Array.prototype.slice.call(band.querySelectorAll('[data-showcase]'));
    if (!track || !spacer) return;

    var pinned = false;
    var travel = 0;

    var cardStep = function () {
      var card = track.querySelector('.showcase-card');
      if (!card) return track.clientWidth;
      var gap = parseFloat(window.getComputedStyle(track).columnGap) || 0;
      return card.getBoundingClientRect().width + gap;
    };

    var sync = function () {
      var max = track.scrollWidth - track.clientWidth;
      var atStart = track.scrollLeft <= 1;
      var atEnd = track.scrollLeft >= max - 1;

      buttons.forEach(function (button) {
        button.disabled = Number(button.dataset.showcase) < 0 ? atStart : atEnd;
      });
    };

    /* 吸顶期间：展示区静态顶边越过视口顶多少，轨道就横移多少，到行程走完后自然放行 */
    var update = function () {
      if (!pinned) return;
      var startY = spacer.getBoundingClientRect().top + window.scrollY - band.offsetHeight;
      track.scrollLeft = Math.min(Math.max(window.scrollY - startY, 0), travel);
    };

    var layout = function () {
      pinned = finePointer.matches;
      band.classList.toggle('is-pinned', pinned);

      if (!pinned) {
        spacer.style.height = '';
        band.style.removeProperty('--showcase-lift');
        sync();
        return;
      }

      travel = Math.max(track.scrollWidth - track.clientWidth, 0);
      spacer.style.height = travel + 'px';

      /* 整组上移半个「标题行高 + 间距」再回退 28px：标题位置不变，卡片内容略低于视口垂直中心 */
      var head = band.querySelector('.showcase-head');
      var gap = parseFloat(window.getComputedStyle(track).marginBlockStart) || 0;
      var lift = (head ? head.offsetHeight + gap : 0) / 2 - 28;
      band.style.setProperty('--showcase-lift', lift + 'px');

      update();
      sync();
    };

    buttons.forEach(function (button) {
      button.addEventListener('click', function () {
        var dir = Number(button.dataset.showcase) < 0 ? -1 : 1;
        var unit = cardStep();
        var behavior = reduceMotion.matches ? 'auto' : 'smooth';

        if (!pinned) {
          /* 按卡片序号定位，而不是相对当前位置加减一步：
             横向停在两张之间时，相对位移会把落点带到两张中间 */
          var pos = track.scrollLeft / unit;
          var index = dir > 0 ? Math.floor(pos + 0.001) + 1 : Math.ceil(pos - 0.001) - 1;
          track.scrollTo({ left: Math.max(index, 0) * unit, behavior: behavior });
          return;
        }

        /* 同理：先把当前纵向进度换算成卡片序号，再定位到相邻那一张，最后夹在吸顶行程内 */
        var startY = spacer.getBoundingClientRect().top + window.scrollY - band.offsetHeight;
        var at = (window.scrollY - startY) / unit;
        var next = dir > 0 ? Math.floor(at + 0.001) + 1 : Math.ceil(at - 0.001) - 1;
        var target = Math.min(Math.max(next * unit, 0), travel);
        navHoldUntil = Date.now() + 1200;
        window.scrollTo({ top: startY + target, behavior: behavior });
      });
    });

    track.addEventListener('scroll', sync, { passive: true });
    window.addEventListener('scroll', update, { passive: true });
    window.addEventListener('resize', layout);
    if (finePointer.addEventListener) finePointer.addEventListener('change', layout);

    layout();
  });

  /* ===== 导航：向下收起，向上出现 ===== */

  var navLastY = window.scrollY;
  var navTicking = false;
  var navHoldUntil = 0;

  var updateNav = function () {
    navTicking = false;
    if (!siteNav) return;

    var y = window.scrollY;
    var delta = y - navLastY;
    if (Math.abs(delta) < 6) return;
    navLastY = y;

    /* 箭头翻页触发的程序滚动不算用户上滑，保持顶栏当前显隐 */
    if (Date.now() < navHoldUntil) return;

    var keepVisible = y <= 52 || siteNav.classList.contains('is-open') || siteNav.contains(document.activeElement);
    siteNav.classList.toggle('is-hidden', delta > 0 && !keepVisible);
  };

  window.addEventListener('scroll', function () {
    if (navTicking) return;
    navTicking = true;
    window.requestAnimationFrame(updateNav);
  }, { passive: true });

  /* ===== 初始化 ===== */

  applyLang(lang);
  syncControls();
})();
