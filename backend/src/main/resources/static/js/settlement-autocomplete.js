// Településjavaslatok: a data-settlement-autocomplete attribútumú mezőhöz tartozó <datalist> elemet tölti fel.
// JavaScript nélkül is működik az űrlap: a szerver a begépelt szöveget ellenőrzi.
(function () {
  function fill(list, items) {
    while (list.firstChild) list.removeChild(list.firstChild);
    items.forEach(function (item) {
      var option = document.createElement('option');
      option.value = item.label;
      list.appendChild(option);
    });
  }

  function attach(input) {
    var list = document.getElementById(input.getAttribute('list'));
    if (!list || !window.fetch) return;
    var timer;
    var lastQuery = '';
    input.addEventListener('input', function () {
      clearTimeout(timer);
      var query = input.value.trim();
      if (query.length < 2 || query === lastQuery) return;
      timer = setTimeout(function () {
        lastQuery = query;
        fetch(input.dataset.settlementAutocomplete + '?q=' + encodeURIComponent(query), {
          headers: { Accept: 'application/json' }
        })
          .then(function (response) { return response.ok ? response.json() : []; })
          .then(function (items) { if (input.value.trim() === query) fill(list, items); })
          .catch(function () { /* javaslat nélkül is beküldhető */ });
      }, 200);
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('[data-settlement-autocomplete]').forEach(attach);
  });
})();
