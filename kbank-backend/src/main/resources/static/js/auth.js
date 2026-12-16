/*
 * K BANK UI - login and registration.
 *
 * Logs in / registers through the existing backend REST endpoints and stores
 * the returned JWT. There is NO second authentication system; after login the
 * token is used as the Bearer credential for all /api/** calls.
 */
(function () {
    'use strict';

    var api = window.KBApi;

    document.addEventListener('DOMContentLoaded', function () {
        var loginForm = document.getElementById('login-form');
        var registerForm = document.getElementById('register-form');

        if (loginForm) {
            loginForm.addEventListener('submit', function (e) {
                e.preventDefault();
                var submitBtn = loginForm.querySelector('button[type="submit"]');
                submitBtn.disabled = true;
                window.KB.showMessage('msg', 'info', 'Signing in', '');

                var payload = {
                    username: document.getElementById('username').value.trim(),
                    password: document.getElementById('password').value
                };

                api.post('/api/auth/login', payload).then(function (res) {
                    api.setToken(res.token);
                    return window.KB.currentUser();
                }).then(function (user) {
                    window.location.href = user.role === 'ADMIN' ? '/admin' : '/dashboard';
                }).catch(function (err) {
                    submitBtn.disabled = false;
                    window.KB.showError('msg', err, 'Unable to sign in. Check your credentials.');
                });
            });
        }

        if (registerForm) {
            registerForm.addEventListener('submit', function (e) {
                e.preventDefault();
                var submitBtn = registerForm.querySelector('button[type="submit"]');
                submitBtn.disabled = true;
                window.KB.showMessage('msg', 'info', 'Creating account', '');

                var payload = {
                    username: document.getElementById('username').value.trim(),
                    email: document.getElementById('email').value.trim(),
                    password: document.getElementById('password').value,
                    firstName: document.getElementById('firstName').value.trim(),
                    middleName: document.getElementById('middleName').value.trim() || null,
                    lastName: document.getElementById('lastName').value.trim(),
                    phone: document.getElementById('phone').value.trim() || null,
                    address: document.getElementById('address').value.trim() || null
                };

                api.post('/api/auth/register', payload).then(function (res) {
                    api.setToken(res.token);
                    window.location.href = '/dashboard';
                }).catch(function (err) {
                    submitBtn.disabled = false;
                    window.KB.showError('msg', err, 'Unable to create the account.');
                });
            });
        }
    });
})();