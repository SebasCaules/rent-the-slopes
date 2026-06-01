(function () {
    var modalEl = document.getElementById('deactivate-account-confirm-modal');
    if (!modalEl) return;
    var bodyEl     = document.getElementById('deactivate-account-confirm-modal-body');
    var confirmBtn = document.getElementById('deactivate-account-confirm-modal-confirm-btn');
    var iconBg     = document.getElementById('deactivate-account-confirm-modal-icon-bg');
    var iconEl     = document.getElementById('deactivate-account-confirm-modal-icon');
    var bsModal    = new bootstrap.Modal(modalEl);

    iconBg.classList.add('modal-icon-bg--danger');
    iconEl.className = 'bi bi-person-x modal-icon--danger';
    bodyEl.textContent = document.getElementById('deactivate-confirm-body-text').textContent;
    confirmBtn.classList.remove('btn-primary-custom');
    confirmBtn.classList.add('btn-danger-custom');

    var triggerBtn = document.querySelector('[data-deactivate-trigger]');
    if (triggerBtn) {
        triggerBtn.addEventListener('click', function () {
            bsModal.show();
        });
    }
    confirmBtn.addEventListener('click', function () {
        var form = document.getElementById('deactivate-account-form');
        if (form) {
            confirmBtn.disabled = true;
            form.submit();
        }
    });
}());
