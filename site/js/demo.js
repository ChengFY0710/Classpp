/* 设计章节的 token 演示：主题、课程卡、磨砂、动效、字号圆角与色板 */
(function () {
  'use strict';

  var api = window.Classpp;
  if (!api) return;

  var root = document.documentElement;

  function $(selector, scope) {
    return (scope || document).querySelector(selector);
  }

  function $$(selector, scope) {
    return Array.prototype.slice.call((scope || document).querySelectorAll(selector));
  }

  function setChecked(buttons, value, attr) {
    buttons.forEach(function (button) {
      button.setAttribute('aria-checked', String(button.dataset[attr] === value));
    });
  }

  /* ===== 主题与深浅 ===== */

  var accentButtons = $$('#demo-theme .swatch');
  var modeButtons = $$('#demo-theme [data-theme-choice]');
  var liveValues = $$('[data-live]');

  function currentAccent() {
    return root.dataset.accent || 'blue';
  }

  function currentMode() {
    return root.dataset.theme || 'system';
  }

  function updateLive() {
    liveValues.forEach(function (node) {
      node.textContent = api.resolve(node.dataset.live);
    });
  }

  accentButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      api.setAccent(button.dataset.accent);
    });
  });

  modeButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      api.setTheme(button.dataset.themeChoice);
    });
  });

  api.on('accent', function (value) {
    setChecked(accentButtons, value, 'accent');
    updateLive();
  });

  api.on('theme', function (value) {
    setChecked(modeButtons, value, 'themeChoice');
    updateLive();
  });

  setChecked(accentButtons, currentAccent(), 'accent');
  setChecked(modeButtons, currentMode(), 'themeChoice');
  updateLive();

  /* ===== 课程卡 ===== */

  var COURSE_COLORS = [
    'pink', 'lilac', 'purple', 'blue', 'skyblue', 'steelblue', 'iceblue', 'aqua', 'teal',
    'green', 'brightgreen', 'mint', 'greentwo', 'olive', 'lemon', 'yellow', 'orange', 'coral'
  ];

  var stage = $('#course-stage');
  var cards = $$('.course-card', stage);
  var colorBox = $('#course-colors');

  COURSE_COLORS.forEach(function (name, index) {
    var button = document.createElement('button');
    button.type = 'button';
    button.className = 'swatch';
    button.setAttribute('role', 'radio');
    button.setAttribute('aria-checked', String(index === 3));
    button.setAttribute('aria-label', name);
    button.dataset.color = name;
    button.style.setProperty('--swatch', 'var(--course-' + name + ')');
    colorBox.appendChild(button);
  });

  var colorButtons = $$('.swatch', colorBox);

  colorButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      setChecked(colorButtons, button.dataset.color, 'color');
      cards.forEach(function (card) {
        card.style.setProperty('--course-color', 'var(--course-' + button.dataset.color + ')');
      });
    });
  });

  var radiusInput = $('#course-radius');
  var radiusOut = $('#course-radius-out');
  radiusInput.addEventListener('input', function () {
    stage.style.setProperty('--r-course', radiusInput.value + 'px');
    radiusOut.textContent = radiusInput.value + 'dp';
  });

  var scaleInput = $('#course-scale');
  var scaleOut = $('#course-scale-out');
  scaleInput.addEventListener('input', function () {
    stage.style.setProperty('--course-scale', scaleInput.value);
    scaleOut.textContent = Math.round(scaleInput.value * 100) + '%';
  });

  var styleButtons = $$('[data-card-style]');
  styleButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      setChecked(styleButtons, button.dataset.cardStyle, 'cardStyle');
      stage.dataset.cardStyle = button.dataset.cardStyle;
    });
  });

  var teacherInput = $('#course-teacher');
  teacherInput.addEventListener('change', function () {
    stage.classList.toggle('hide-teacher', !teacherInput.checked);
  });

  var offweekInput = $('#course-offweek');
  offweekInput.addEventListener('change', function () {
    stage.classList.toggle('hide-offweek', !offweekInput.checked);
  });

  var gridInput = $('#course-grid');
  gridInput.addEventListener('change', function () {
    stage.classList.toggle('has-grid', gridInput.checked);
  });

  var bgInput = $('#course-bg');
  var blurInput = $('#course-blur');
  var blurOut = $('#course-blur-out');
  var brightInput = $('#course-bright');
  var brightOut = $('#course-bright-out');

  function applyBackground() {
    stage.classList.toggle('has-bg', bgInput.checked);
    var blur = (blurInput.value / 100) * 30;
    stage.style.setProperty('--demo-blur', blur.toFixed(1) + 'px');
    blurOut.textContent = blurInput.value + '%';

    var brightness = Number(brightInput.value);
    var alpha = Math.abs(brightness) / 100;
    var tone = brightness < 0 ? '0,0,0' : '255,255,255';
    stage.style.setProperty(
      '--demo-shade',
      'linear-gradient(rgba(' + tone + ',' + alpha.toFixed(2) + '), rgba(' + tone + ',' + alpha.toFixed(2) + '))'
    );
    brightOut.textContent = (brightness > 0 ? '+' : '') + brightness + '%';
  }

  [bgInput, blurInput, brightInput].forEach(function (input) {
    input.addEventListener('input', applyBackground);
  });

  applyBackground();

  /* ===== 磨砂 ===== */

  var hazeStage = $('#haze-stage');
  var hazeButtons = $$('[data-haze]');

  hazeButtons.forEach(function (button) {
    button.addEventListener('click', function () {
      setChecked(hazeButtons, button.dataset.haze, 'haze');
      hazeStage.dataset.haze = button.dataset.haze;
    });
  });

  /* ===== 动效 ===== */

  var replayButton = $('#motion-replay');
  var replayTarget = $('#motion-target');

  replayButton.addEventListener('click', function () {
    if (!replayTarget.animate) return;
    replayTarget.animate(
      [
        { opacity: 0, transform: 'translateY(8px) scale(.97)', filter: 'blur(12px)' },
        { opacity: 1, transform: 'none', filter: 'blur(0px)' }
      ],
      { duration: 260, easing: 'cubic-bezier(.4, 0, .2, 1)' }
    );
  });

  var textButton = $('#motion-text');
  var textTarget = $('#motion-text-target');
  var textIndex = 0;

  function textVariants() {
    return [
      api.t('demo.motionTextA', '第 13 周'),
      api.t('demo.motionTextB', '第 14 周'),
      api.t('demo.motionTextC', '第 15 周')
    ];
  }

  textButton.addEventListener('click', function () {
    if (!textTarget.animate) return;
    var variants = textVariants();
    textIndex = (textIndex + 1) % variants.length;
    var next = variants[textIndex];
    var out = textTarget.animate(
      [
        { opacity: 1, filter: 'blur(0px)' },
        { opacity: 0, filter: 'blur(8px)' }
      ],
      { duration: 140, easing: 'cubic-bezier(.4, 0, .2, 1)', fill: 'forwards' }
    );
    out.onfinish = function () {
      textTarget.textContent = next;
      textTarget.animate(
        [
          { opacity: 0, filter: 'blur(8px)' },
          { opacity: 1, filter: 'blur(0px)' }
        ],
        { duration: 180, easing: 'cubic-bezier(.4, 0, .2, 1)' }
      );
      out.cancel();
    };
  });

  api.on('lang', function () {
    textIndex = 0;
  });

  var menuButton = $('#motion-menu');
  var menuCard = $('#motion-menu-card');

  menuButton.addEventListener('click', function () {
    if (!menuCard.animate) return;
    menuCard.animate(
      [
        { opacity: 0, transform: 'scale(.3)', offset: 0 },
        { opacity: 1, transform: 'scale(1.05)', offset: 0.4545 },
        { opacity: 1, transform: 'scale(1)', offset: 1 }
      ],
      { duration: 440, easing: 'cubic-bezier(.32, .72, 0, 1)' }
    );
  });

  /* ===== 曲线 ===== */

  var CURVES = [
    '--ease-standard',
    '--ease-decelerate',
    '--ease-accelerate',
    '--ease-overlay',
    '--ease-expo-out'
  ];

  var curveList = $('#curve-list');

  CURVES.forEach(function (name) {
    var value = api.rawValue(name);
    var points = value.match(/-?\d*\.?\d+/g);
    if (!points || points.length < 4) return;
    var x1 = Number(points[0]);
    var y1 = Number(points[1]);
    var x2 = Number(points[2]);
    var y2 = Number(points[3]);
    var row = document.createElement('div');
    row.className = 'curve-row';
    row.innerHTML =
      '<svg viewBox="0 0 72 48" aria-hidden="true" focusable="false">' +
      '<path d="M0 48 C ' + (x1 * 72).toFixed(1) + ' ' + (48 - y1 * 48).toFixed(1) + ', ' +
      (x2 * 72).toFixed(1) + ' ' + (48 - y2 * 48).toFixed(1) + ', 72 0" fill="none" ' +
      'stroke="var(--primary)" stroke-width="2" stroke-linecap="round"/>' +
      '</svg>' +
      '<span class="curve-name">' + name + '</span>' +
      '<span class="curve-value">' + value + '</span>';
    curveList.appendChild(row);
  });

  /* ===== 字号与圆角 ===== */

  var TYPE_SIZES = [11, 12, 14, 16, 17, 20, 23, 24, 32, 40, 52, 64];
  var typeTable = $('#type-table');

  TYPE_SIZES.forEach(function (size) {
    var row = document.createElement('div');
    row.className = 'type-row';
    row.innerHTML =
      '<span class="type-key">--fs-' + size + '</span>' +
      '<span class="type-sample" style="font-size: var(--fs-' + size + ')">Classpp 0123</span>';
    typeTable.appendChild(row);
  });

  var RADII = [
    ['sheet', 36],
    ['dialog', 32],
    ['card', 20],
    ['menu', 16],
    ['row', 12],
    ['edit-action', 10],
    ['now-chip', 8],
    ['tag', 6],
    ['pill', 999]
  ];
  var radiusTable = $('#radius-table');

  RADII.forEach(function (entry) {
    var row = document.createElement('div');
    row.className = 'radius-row';
    row.innerHTML =
      '<span class="type-key">--r-' + entry[0] + '</span>' +
      '<span class="radius-box" style="border-radius: var(--r-' + entry[0] + ')"></span>' +
      '<span class="radius-name">' + (entry[1] === 999 ? '999px' : entry[1] + 'px') + '</span>';
    radiusTable.appendChild(row);
  });

  /* ===== 色板 ===== */

  function paletteItem(name, lightName, darkName) {
    var light = api.rawValue(lightName);
    var dark = api.rawValue(darkName);
    var item = document.createElement('div');
    item.className = 'palette-item';
    item.innerHTML =
      '<span class="palette-chip" style="background: var(' + lightName + ')"></span>' +
      '<span class="palette-chip" style="background: var(' + darkName + ')"></span>' +
      '<span class="palette-name">' + name + '</span>' +
      '<span class="palette-hex">' + light + ' / ' + dark + '</span>';
    return item;
  }

  var coursePalette = $('#palette-course');
  COURSE_COLORS.forEach(function (name) {
    coursePalette.appendChild(
      paletteItem(name, '--course-' + name + '-light', '--course-' + name + '-dark')
    );
  });

  var urgentPalette = $('#palette-urgent');
  ['urgent-orange', 'urgent-yellow', 'urgent-green', 'error'].forEach(function (name) {
    urgentPalette.appendChild(paletteItem(name, '--' + name + '-light', '--' + name + '-dark'));
  });

  var auroraPalette = $('#palette-aurora');
  ['bluegreen', 'violet', 'rose', 'amber'].forEach(function (group) {
    var item = document.createElement('div');
    item.className = 'palette-item';
    var stops = [1, 2, 3, 4].map(function (index) {
      return 'var(--aurora-' + group + '-' + index + ')';
    });
    item.innerHTML =
      '<span class="palette-chip" style="background: linear-gradient(90deg, ' + stops.join(', ') + ')"></span>' +
      '<span class="palette-name">' + group + '</span>' +
      '<span class="palette-hex">' + [1, 2, 3, 4].map(function (index) {
        return api.rawValue('--aurora-' + group + '-' + index + '-light');
      }).join(' ') + '</span>';
    auroraPalette.appendChild(item);
  });
})();
