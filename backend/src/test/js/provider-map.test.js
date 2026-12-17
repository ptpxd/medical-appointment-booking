const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const script = fs.readFileSync(path.join(__dirname, '../../main/resources/static/js/provider-map.js'), 'utf8');

function setup(withLeaflet = true) {
  const mapElement = { textContent: '', dataset: {} };
  const errorElement = { textContent: '', hidden: true };
  const document = {
    getElementById: id => ({ 'provider-map': mapElement, 'provider-map-error': errorElement })[id],
    createElement: tag => ({ tagName: tag, textContent: '' }),
    addEventListener: () => {}
  };
  let popup;
  let tileError;
  const drawn = [];
  let zoom;
  const leaflet = {
    map: () => ({ setView(center, level) { zoom = level; return this; } }),
    tileLayer: () => ({
      on(event, handler) { if (event === 'tileerror') tileError = handler; return this; },
      addTo() { return this; }
    }),
    marker: () => { drawn.push('marker'); return { addTo() { return this; }, bindPopup(content) { popup = content; } }; },
    circle: () => { drawn.push('circle'); return { addTo() { return this; }, bindPopup(content) { popup = content; } }; }
  };
  const context = { window: {}, document, L: withLeaflet ? leaflet : undefined };
  vm.runInNewContext(script, context);
  return { render: context.window.renderProviderMap, mapElement, errorElement,
    popup: () => popup, failTile: () => tileError(), drawn, zoom: () => zoom };
}

test('popup displays malicious address as text rather than markup', () => {
  const map = setup();
  const address = '<img src=x onerror=alert(1)>';
  map.render('provider-map', 47.5, 19.0, address);
  assert.equal(map.popup().tagName, 'span');
  assert.equal(map.popup().textContent, address);
});

test('unavailable Leaflet leaves a readable load error pointing to the address', () => {
  const map = setup(false);
  map.render('provider-map', 47.5, 19.0, 'Teszt utca 1.');
  assert.match(map.mapElement.textContent, /nem sikerült betölteni/);
  assert.match(map.mapElement.textContent, /címe fent olvasható/);
});

test('missing coordinates hide the map area instead of reporting a load failure', () => {
  const map = setup();
  map.render('provider-map', NaN, NaN, 'Kossuth utca 49. 4. emelet 14. ajtó');
  assert.equal(map.mapElement.hidden, true);
  assert.equal(map.mapElement.textContent, '');
});

test('tile failures are visible even when Leaflet is loaded', () => {
  const map = setup();
  map.render('provider-map', 47.5, 19.0, 'Teszt utca 1.');
  map.failTile();
  assert.equal(map.errorElement.hidden, false);
  assert.match(map.errorElement.textContent, /nem érhető el/);
});

test('precise location shows a close-up marker', () => {
  const map = setup();
  map.render('provider-map', 47.5, 19.0, 'Teszt utca 1.', true);
  assert.deepEqual(map.drawn, ['marker']);
  assert.equal(map.zoom(), 17);
});

test('approximate location shows the settlement area instead of a misleading marker', () => {
  const map = setup();
  map.render('provider-map', 47.5, 19.0, 'Teszt utca 1.', false);
  assert.deepEqual(map.drawn, ['circle']);
  assert.equal(map.zoom(), 13);
  assert.equal(map.popup().textContent, 'Teszt utca 1.');
});
