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
  var langHooks = [];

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

    langHooks.forEach(function (hook) {
      hook();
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
  var reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  var dotBars = [];

  showcaseBands.forEach(function (band) {
    var track = band.querySelector('.showcase-track');
    var buttons = Array.prototype.slice.call(band.querySelectorAll('[data-showcase]'));
    if (!track) return;

    var cards = Array.prototype.slice.call(track.querySelectorAll('.showcase-card'));

    /* 指示器挂在展示区末尾：sticky 让它在展示区内顶住视口底部，滚出展示区后跟着页面走 */
    var dots = document.createElement('div');
    dots.className = 'showcase-dots';
    dots.setAttribute('role', 'group');

    var dotButtons = cards.map(function (card, index) {
      var dot = document.createElement('button');
      dot.type = 'button';
      dot.className = 'showcase-dot';
      dot.dataset.index = String(index);
      dots.appendChild(dot);
      return dot;
    });

    band.appendChild(dots);
    dotBars.push({ band: band, dots: dots });

    var step = 0;

    var cardStep = function () {
      var card = track.querySelector('.showcase-card');
      if (!card) return track.clientWidth;
      var gap = parseFloat(window.getComputedStyle(track).columnGap) || 0;
      return card.getBoundingClientRect().width + gap;
    };

    /* 圆点文案取卡片标题，语言切换后重新同步 */
    var syncDotLabels = function () {
      dots.setAttribute('aria-label', track.getAttribute('aria-label') || '');
      dotButtons.forEach(function (dot, index) {
        var title = cards[index].querySelector('h4');
        dot.setAttribute('aria-label', title ? title.textContent : String(index + 1));
      });
    };

    langHooks.push(syncDotLabels);
    syncDotLabels();

    var sync = function () {
      var max = track.scrollWidth - track.clientWidth;
      var atStart = track.scrollLeft <= 1;
      var atEnd = track.scrollLeft >= max - 1;

      buttons.forEach(function (button) {
        button.disabled = Number(button.dataset.showcase) < 0 ? atStart : atEnd;
      });

      var active = Math.min(Math.max(Math.round(track.scrollLeft / (step || 1)), 0), dotButtons.length - 1);
      dotButtons.forEach(function (dot, index) {
        if (index === active) dot.setAttribute('aria-current', 'true');
        else dot.removeAttribute('aria-current');
      });
    };

    var goTo = function (index) {
      var unit = cardStep();
      var target = Math.min(Math.max(index, 0) * unit, Math.max(track.scrollWidth - track.clientWidth, 0));
      track.scrollTo({ left: target, behavior: reduceMotion.matches ? 'auto' : 'smooth' });
    };

    var layout = function () {
      step = cardStep();
      sync();
    };

    buttons.forEach(function (button) {
      button.addEventListener('click', function () {
        /* 按卡片序号定位，而不是相对当前位置加减一步：
           横向停在两张之间时，相对位移会把落点带到两张中间 */
        var dir = Number(button.dataset.showcase) < 0 ? -1 : 1;
        var pos = track.scrollLeft / cardStep();
        goTo(dir > 0 ? Math.floor(pos + 0.001) + 1 : Math.ceil(pos - 0.001) - 1);
      });
    });

    dotButtons.forEach(function (dot) {
      dot.addEventListener('click', function () {
        goTo(Number(dot.dataset.index));
      });
    });

    track.addEventListener('scroll', sync, { passive: true });
    window.addEventListener('resize', layout);

    layout();
  });

  /* 展示区顶边滚到视口中线时指示器弹出；位置交给 sticky，不做 JS 跟随 */
  var dotsTicking = false;

  var updateDots = function () {
    dotsTicking = false;
    var trigger = window.innerHeight * 0.5;
    dotBars.forEach(function (item) {
      item.dots.classList.toggle('is-shown', item.band.getBoundingClientRect().top <= trigger);
    });
  };

  window.addEventListener('scroll', function () {
    if (dotsTicking) return;
    dotsTicking = true;
    window.requestAnimationFrame(updateDots);
  }, { passive: true });
  window.addEventListener('resize', updateDots);
  updateDots();

  /* ===== 导航：向下收起，向上出现 ===== */

  var navLastY = window.scrollY;
  var navTicking = false;

  var updateNav = function () {
    navTicking = false;
    if (!siteNav) return;

    var y = window.scrollY;
    var delta = y - navLastY;
    if (Math.abs(delta) < 6) return;
    navLastY = y;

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
