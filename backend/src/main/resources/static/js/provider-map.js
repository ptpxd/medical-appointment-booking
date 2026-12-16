(function () {
  window.renderProviderMap = function (elementId, latitude, longitude, address) {
    var element = document.getElementById(elementId);
    if (!element) return;

    var validCoordinates = Number.isFinite(latitude) && Number.isFinite(longitude)
      && latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180;
    if (!validCoordinates) {
      // A szerveroldali sablon ilyenkor külön tájékoztat; itt csak üresen hagyjuk a térképhelyet.
      element.hidden = true;
      return;
    }
    if (typeof L === 'undefined') {
      element.textContent = 'A térképet most nem sikerült betölteni. A rendelő címe fent olvasható.';
      return;
    }

    var map = L.map(elementId).setView([latitude, longitude], 14);
    var error = document.getElementById(elementId + '-error');
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors'
    }).on('tileerror', function () {
      if (error) {
        error.textContent = 'A térkép most nem érhető el. A cím fent olvasható.';
        error.hidden = false;
      }
    }).addTo(map);
    var popup = document.createElement('span');
    popup.textContent = address || '';
    L.marker([latitude, longitude]).addTo(map).bindPopup(popup);
  };

  document.addEventListener('DOMContentLoaded', function () {
    var element = document.getElementById('provider-map');
    if (!element) return;
    var latitude = element.dataset.latitude === undefined ? NaN : Number(element.dataset.latitude);
    var longitude = element.dataset.longitude === undefined ? NaN : Number(element.dataset.longitude);
    window.renderProviderMap('provider-map', latitude, longitude, element.dataset.address || '');
  });
})();