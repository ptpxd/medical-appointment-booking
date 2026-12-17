const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const script = fs.readFileSync(path.join(__dirname, '../../main/resources/static/js/location-picker.js'), 'utf8');

function element(extra = {}) {
  const listeners = {};
  return Object.assign({
    value: '', textContent: '', hidden: false, dataset: {},
    addEventListener(event, handler) { listeners[event] = handler; },
    fire(event) { listeners[event](); }
  }, extra);
}

function setup({ latitude = '', longitude = '', withLeaflet = true } = {}) {
  const elements = {
    'location-picker': element({ dataset: { centerLatitude: '47.5333', centerLongitude: '21.6333', centerZoom: '13' } }),
    latitude: element({ value: latitude }),
    longitude: element({ value: longitude }),
    'location-picker-status': element(),
    'location-picker-clear': element({ hidden: true }),
    settlement: element()
  };
  const doc = { getElementById: id => elements[id], addEventListener: () => {} };
  let mapClick;
  const markers = [];
  const leaflet = {
    map: () => ({
      setView() { return this; },
      on(event, handler) { if (event === 'click') mapClick = handler; },
      removeLayer(layer) { layer.removed = true; }
    }),
    tileLayer: () => ({ on() { return this; }, addTo() { return this; } }),
    marker(point) {
      const marker = { point, on() {}, addTo() { return this; }, setLatLng(p) { this.point = p; }, getLatLng() { return this.point; } };
      markers.push(marker);
      return marker;
    }
  };
  const context = { window: {}, document: doc, Number, L: undefined };
  vm.runInNewContext(script, context);
  context.window.setupLocationPicker(doc, withLeaflet ? leaflet : null);
  return { elements, markers, click: (lat, lng) => mapClick({ latlng: { lat, lng } }) };
}

test('clicking the map fills the hidden coordinates and offers removal', () => {
  const picker = setup();
  assert.match(picker.elements['location-picker-status'].textContent, /Nincs megjelölve/);
  picker.click(47.5289012, 21.6254023);
  assert.equal(picker.elements.latitude.value, '47.528901');
  assert.equal(picker.elements.longitude.value, '21.625402');
  assert.equal(picker.elements['location-picker-clear'].hidden, false);
  assert.match(picker.elements['location-picker-status'].textContent, /Megjelölt hely/);
});

test('an existing pin is shown and can be removed', () => {
  const picker = setup({ latitude: '47.5', longitude: '21.6' });
  assert.equal(picker.markers.length, 1);
  picker.elements['location-picker-clear'].fire('click');
  assert.equal(picker.elements.latitude.value, '');
  assert.equal(picker.markers[0].removed, true);
  assert.equal(picker.elements['location-picker-clear'].hidden, true);
});

test('changing the settlement drops the old pin and says what to do', () => {
  const picker = setup({ latitude: '47.5', longitude: '21.6' });
  picker.elements.settlement.fire('change');
  assert.equal(picker.elements.longitude.value, '');
  assert.match(picker.elements['location-picker-status'].textContent, /jelölje meg újra/);
});

test('without Leaflet the stored pin is kept and the user is told', () => {
  const picker = setup({ latitude: '47.5', longitude: '21.6', withLeaflet: false });
  assert.equal(picker.elements.latitude.value, '47.5');
  assert.equal(picker.elements['location-picker'].hidden, true);
  assert.match(picker.elements['location-picker-status'].textContent, /megjelölt hely megmarad/);
});
