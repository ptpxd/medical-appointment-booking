(function () {
  document.addEventListener('submit', function (event) {
    var form = event.target;
    if (!(form instanceof HTMLFormElement) || event.defaultPrevented) return;

    if (form.getAttribute('aria-busy') === 'true') {
      event.preventDefault();
      return;
    }

    var status = form.querySelector('[data-submit-status]');
    if (!status) {
      status = document.createElement('p');
      status.className = 'form-status';
      status.dataset.submitStatus = '';
      status.setAttribute('role', 'status');
      status.setAttribute('aria-live', 'polite');
      status.setAttribute('aria-atomic', 'true');
      form.appendChild(status);
    }

    form.setAttribute('aria-busy', 'true');
    var submitter = event.submitter;
    var label = submitter instanceof HTMLButtonElement ? submitter.textContent.trim() : '';
    status.textContent = label
      ? label + ' folyamatban.'
      : 'A kérés feldolgozása folyamatban.';
  });
})();