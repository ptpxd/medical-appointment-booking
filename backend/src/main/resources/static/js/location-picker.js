// Helyjelölő a szolgáltatói profilon (spec 011): kattintás vagy húzás a térképen → rejtett latitude/longitude mezők.
// JavaScript vagy Leaflet nélkül a rejtett mezők változatlanok maradnak, így a korábbi jelölés sem vész el.
(function () {
  function coordinate(value) {
    var number = Number(value);
    return value !== '' && Number.isFinite(number) ? number : NaN;
  }

  window.setupLocationPicker = function (doc, leaflet) {
    var element = doc.getElementById('location-picker');
    if (!element) return null;
    var latitude = doc.getElementById('latitude');
    var longitude = doc.getElementById('longitude');
    var status = doc.getElementById('location-picker-status');
    var clear = doc.getElementById('location-picker-clear');
    var settlement = doc.getElementById('settlement');

    if (!leaflet) {
      element.hidden = true;
      status.textContent = 'A térképet most nem sikerült betölteni. '
        + (latitude.value ? 'A korábban megjelölt hely megmarad.' : 'A hely a település középpontja marad.');
      return null;
    }

    var map = leaflet.map('location-picker').setView(
      [Number(element.dataset.centerLatitude), Number(element.dataset.centerLongitude)],
      Number(element.dataset.centerZoom) || 7);
    leaflet.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors'
    }).on('tileerror', function () {
      status.textContent = 'A térkép most nem érhető el; a jelölő később is megadható.';
    }).addTo(map);

    var marker = null;

    function describe() {
      clear.hidden = !marker;
      status.textContent = marker
        ? 'Megjelölt hely: ' + Number(latitude.value).toFixed(5) + ', ' + Number(longitude.value).toFixed(5)
          + '. Mentéskor ez jelenik meg a nyilvános térképen.'
        : 'Nincs megjelölve pontos hely: a térkép a település környékét mutatja.';
    }

    function place(point) {
      latitude.value = point.lat.toFixed(6);
      longitude.value = point.lng.toFixed(6);
      if (marker) {
        marker.setLatLng(point);
      } else {
        marker = leaflet.marker(point, { draggable: true, keyboard: true, title: 'A rendelő helye' }).addTo(map);
        marker.on('dragend', function () { place(marker.getLatLng()); });
      }
      describe();
    }

    function remove() {
      latitude.value = '';
      longitude.value = '';
      if (marker) {
        map.removeLayer(marker);
        marker = null;
      }
      describe();
    }

    var initialLatitude = coordinate(latitude.value);
    var initialLongitude = coordinate(longitude.value);
    if (Number.isFinite(initialLatitude) && Number.isFinite(initialLongitude)) {
      place({ lat: initialLatitude, lng: initialLongitude });
    } else {
      describe();
    }
    map.on('click', function (event) { place(event.latlng); });
    clear.addEventListener('click', remove);
    if (settlement) {
      // Másik településnél a régi jelölő valószínűleg rossz helyen van: töröljük, és megmondjuk, mi a teendő.
      settlement.addEventListener('change', function () {
        if (!marker) return;
        remove();
        status.textContent = 'A település megváltozott, ezért a jelölőt töröltük. Mentés után jelölje meg újra '
          + 'a rendelő helyét az új településen.';
      });
    }
    return { place: place, remove: remove };
  };

  document.addEventListener('DOMContentLoaded', function () {
    window.setupLocationPicker(document, typeof L === 'undefined' ? null : L);
  });
})();
