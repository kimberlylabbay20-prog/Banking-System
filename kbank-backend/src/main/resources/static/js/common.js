/*
 * K BANK UI - shared helpers: auth-aware page boot, navigation, rendering.
 *
 * The real security boundary is the backend REST API. This file only
 * improves UX (show/hide nav, redirect unauthenticated users to login).
 */
(function () {
    'use strict';

    var api = window.KBApi;

    function escapeHtml(value) {
        if (value === null || value === undefined) { return ''; }
        return String(value).replace(/[&<>"']/g, function (c) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
        });
    }

    function node(tag, cls, text) {
        var el = document.createElement(tag);
        if (cls) { el.className = cls; }
        if (text !== undefined && text !== null) { el.textContent = text; }
        return el;
    }

    function money(amount) {
        if (amount === null || amount === undefined) { return '—'; }
        var n = Number(amount);
        return '₱' + n.toLocaleString('en-PH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function moneyInputHint(text) { return text; }

    function statusBadge(status) {
        var cls = 'badge-active';
        if (status === 'FROZEN') { cls = 'badge-frozen'; }
        else if (status === 'CLOSED') { cls = 'badge-closed'; }
        else if (status === 'INACTIVE') { cls = 'badge-inactive'; }
        else if (status === 'LOCKED') { cls = 'badge-locked'; }
        return '<span class="badge ' + cls + '">' + escapeHtml(status) + '</span>';
    }

    function typeBadge(type) {
        return '<span class="badge badge-type">' + escapeHtml(type) + '</span>';
    }

    function showMessage(containerId, kind, title, detail, detailList) {
        var container = document.getElementById(containerId);
        if (!container) { return; }
        container.innerHTML = '';
        var div = node('div', 'alert alert-' + (kind || 'info'));
        if (title) { div.appendChild(node('strong', 'alert-title', title)); }
        var body = node('div', 'alert-body');
        if (detail) {
            var p = node('p', '', detail);
            body.appendChild(p);
        }
        if (detailList && detailList.length) {
            var ul = document.createElement('ul');
            ul.className = 'error-list';
            detailList.forEach(function (item) {
                ul.appendChild(node('li', '', item));
            });
            body.appendChild(ul);
        }
        div.appendChild(body);
        container.appendChild(div);
    }

    function showError(containerId, err, fallback) {
        var msg = (err && err.message) ? err.message : (fallback || 'Something went wrong. Please try again.');
        var detailList = null;
        if (err && err.data && err.data.errors && Array.isArray(err.data.errors)) {
            msg = err.data.message || 'Request failed';
            detailList = err.data.errors;
        }
        var status = (err && err.status) ? ('Error ' + err.status) : 'Error';
        showMessage(containerId, 'danger', status, msg, detailList);
    }

    function currentUser() {
        if (window.__kbUser) {
            return Promise.resolve(window.__kbUser);
        }
        return api.get('/api/me').then(function (user) {
            window.__kbUser = user;
            return user;
        });
    }

    function logout() {
        api.clearToken();
        window.location.href = '/login?reason=logout';
    }

    function buildNav(user) {
        var isAdmin = user.role === 'ADMIN';
        var current = window.location.pathname;
        var links = [];

        function add(href, label) { links.push({ href: href, label: label }); }

        if (isAdmin) {
            add('/admin', 'Dashboard');
            add('/admin/customers', 'Customers');
            add('/admin/accounts', 'Accounts');
            add('/admin/transactions', 'Transactions');
        } else {
            add('/dashboard', 'Dashboard');
            add('/accounts', 'Accounts');
            add('/transfer', 'Transfer');
            add('/transactions', 'Transactions');
            add('/profile', 'Profile');
        }

        var brandHref = isAdmin ? '/admin' : '/dashboard';
        var html = '<header class="topbar"><div class="topbar-inner container">'
            + '<a class="brand" href="' + brandHref + '">K&nbsp;BANK</a>'
            + '<button type="button" class="nav-toggle" aria-label="Toggle menu" '
            + 'onclick="document.querySelector(\'.nav-links\').classList.toggle(\'open\')">☰</button>'
            + '<nav class="nav-links">';
        links.forEach(function (link) {
            var active = current === link.href ? ' active' : '';
            html += '<a class="nav-link' + active + '" href="' + link.href + '">' + escapeHtml(link.label) + '</a>';
        });
        html += '<span class="nav-user">' + escapeHtml(user.username) + '</span>';
        html += '<a class="nav-link" href="#" data-logout>Logout</a>';
        html += '</nav></div></header>';
        document.getElementById('nav').innerHTML = html;
        var logoutLink = document.querySelector('[data-logout]');
        if (logoutLink) {
            logoutLink.addEventListener('click', function (e) {
                e.preventDefault();
                logout();
            });
        }
    }

    /**
     * Boot a protected page: ensure a valid session, optionally require ADMIN,
     * then render the navigation. Redirects to /login for 401, or to the
     * customer dashboard when a non-admin visits an admin page.
     */
    function boot(requireAdmin) {
        return currentUser().catch(function (err) {
            if (err.status === 401) {
                window.location.href = '/login?reason=expired';
                throw err;
            }
            showMessage('toast', 'danger', 'Error', err.message);
            return null;
        }).then(function (user) {
            if (!user) { return null; }
            if (requireAdmin && user.role !== 'ADMIN') {
                window.location.replace('/dashboard');
                return null;
            }
            buildNav(user);
            var userTargets = document.querySelectorAll('[data-username]');
            for (var i = 0; i < userTargets.length; i++) {
                userTargets[i].textContent = user.username;
            }
            return user;
        });
    }

    window.KB = {
        get api() { return api; },
        escapeHtml: escapeHtml,
        node: node,
        money: money,
        statusBadge: statusBadge,
        typeBadge: typeBadge,
        showMessage: showMessage,
        showError: showError,
        currentUser: currentUser,
        logout: logout,
        boot: boot
    };
})();