(function () {
    var form = document.querySelector('.review-form');
    if (!form) return;
    form.addEventListener('submit', function (e) {
        if (!e.defaultPrevented) {
            var submitBtn = form.querySelector('[type="submit"]');
            if (submitBtn) submitBtn.disabled = true;
        }
    });
}());
