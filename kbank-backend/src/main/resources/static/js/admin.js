/*
 * K BANK UI - admin pages.
 *
 * Every data call here hits the /api/admin/** REST endpoints which require the
 * ADMIN role at the backend. The UI never modifies the database directly and
 * never relies on client-side checks for security.
 */
(function () {
    'use strict';

    var api = window.KBApi;
    var KB = window.KB;

    function byId(id) { return document.getElementById(id); }

    function init(page) {
        return KB.boot(true).then(function (user) {
            if (!user) { return; }
            if (page === 'admin-dashboard') { initDashboard(); }
            else if (page === 'admin-customers') { initCustomers(); }
            else if (page === 'admin-accounts') { initAccounts(); }
            else if (page === 'admin-account-detail') { initAccountDetail(); }
            else if (page === 'admin-transactions') { initTransactions(); }
        });
    }

    // ---- Admin dashboard ----
    function initDashboard() {
        api.get('/api/admin/customers').then(function (customers) {
            byId('stat-customers').textContent = customers.length;
        }).catch(showError);

        api.get('/api/admin/accounts').then(function (accounts) {
            byId('stat-accounts').textContent = accounts.length;
        }).catch(showError);
    }

    // ---- Customers ----
    function initCustomers() {
        api.get('/api/admin/customers').then(function (customers) {
            var tbody = byId('customers-body');
            tbody.innerHTML = '';
            if (!customers.length) {
                tbody.innerHTML = '<tr><td colspan="7" class="empty">No customers registered yet.</td></tr>';
                return;
            }
            customers.forEach(function (c) {
                var name = [c.firstName, c.middleName, c.lastName].filter(Boolean).join(' ');
                tbody.insertAdjacentHTML('beforeend',
                    '<tr>'
                    + '<td>' + c.id + '</td>'
                    + '<td>' + KB.escapeHtml(c.username) + '</td>'
                    + '<td>' + KB.escapeHtml(c.email) + '</td>'
                    + '<td>' + KB.escapeHtml(name) + '</td>'
                    + '<td>' + KB.escapeHtml(c.phone || '') + '</td>'
                    + '<td>' + KB.statusBadge(c.status) + '</td>'
                    + '<td>' + KB.escapeHtml(c.createdAt ? c.createdAt.replace('T', ' ').slice(0, 16) : '') + '</td>'
                    + '</tr>');
            });
        }).catch(showError);
    }

    // ---- Accounts (with status management) ----
    function initAccounts() {
        api.get('/api/admin/accounts').then(function (accounts) {
            var tbody = byId('accounts-body');
            tbody.innerHTML = '';
            if (!accounts.length) {
                tbody.innerHTML = '<tr><td colspan="6" class="empty">No accounts yet.</td></tr>';
                return;
            }
            accounts.forEach(function (a) {
                var owner = (a.customerFirstName + ' ' + a.customerLastName).trim();
                tbody.insertAdjacentHTML('beforeend',
                    '<tr data-account-row="' + a.id + '">'
                    + '<td><a href="/admin/accounts/' + a.id + '">' + KB.escapeHtml(a.accountNumber) + '</a></td>'
                    + '<td>' + KB.escapeHtml(owner) + '</td>'
                    + '<td>' + KB.typeBadge(a.accountType) + '</td>'
                    + '<td class="t-right">' + KB.money(a.balance) + '</td>'
                    + '<td>' + KB.statusBadge(a.status) + '</td>'
                    + '<td>'
                    + actionButtons(a)
                    + '</td>'
                    + '</tr>');
            });
            wireActionButtons();
        }).catch(showError);
    }

    function actionButtons(acc) {
        var html = '';
        if (acc.status === 'ACTIVE') {
            html += '<button type="button" class="btn btn-sm btn-warning" data-action="freeze" data-id="' + acc.id + '">Freeze</button> ';
            html += '<button type="button" class="btn btn-sm btn-danger" data-action="close" data-id="' + acc.id + '">Close</button>';
        } else if (acc.status === 'FROZEN') {
            html += '<button type="button" class="btn btn-sm btn-success" data-action="unfreeze" data-id="' + acc.id + '">Unfreeze</button> ';
            html += '<button type="button" class="btn btn-sm btn-danger" data-action="close" data-id="' + acc.id + '">Close</button>';
        } else {
            html += '<span class="card-sub">No actions</span>';
        }
        return html;
    }

    function wireActionButtons() {
        var buttons = document.querySelectorAll('[data-action]');
        for (var i = 0; i < buttons.length; i++) {
            buttons[i].addEventListener('click', function () {
                var action = this.getAttribute('data-action');
                var id = this.getAttribute('data-id');
                performStatusAction(action, id);
            });
        }
    }

    function performStatusAction(action, id) {
        var label = action === 'freeze' ? 'freeze' : (action === 'unfreeze' ? 'unfreeze' : 'close');
        var confirmMsg = 'Are you sure you want to ' + label + ' account #' + id + '?';
        if (!window.confirm(confirmMsg)) { return; }

        api.put('/api/admin/accounts/' + id + '/' + action).then(function (updated) {
            KB.showMessage('msg', 'success', 'Account ' + label + 'd',
                'Account #' + updated.id + ' (' + updated.accountNumber + ') is now ' + updated.status + '.');
            // refresh account list / detail in place
            reloadAfterAction();
        }).catch(function (err) {
            KB.showError('msg', err, 'Unable to ' + label + ' the account.');
        });
    }

    function reloadAfterAction() {
        var page = document.body.getAttribute('data-page');
        if (page === 'admin-account-detail') {
            initAccountDetail();
        } else {
            initAccounts();
        }
    }

    // ---- Account details (with status management) ----
    function initAccountDetail() {
        var id = currentPathId();
        if (!id) { return; }
        api.get('/api/admin/accounts/' + id).then(function (a) {
            var owner = (a.customerFirstName + ' ' + a.customerLastName).trim();
            byId('acc-number').textContent = a.accountNumber;
            byId('acc-owner').textContent = owner;
            byId('acc-type').textContent = a.accountType;
            byId('acc-balance').textContent = KB.money(a.balance);
            byId('acc-status').innerHTML = KB.statusBadge(a.status);
            byId('acc-actions').innerHTML = actionButtons(a);
            wireActionButtons();
        }).catch(showError);
    }

    // ---- Transactions ----
    var txState = { page: 0, size: 20, totalPages: 0, total: 0 };

    function initTransactions() {
        loadTxPage();
        byId('prev-page').addEventListener('click', function () {
            if (txState.page > 0) { txState.page--; loadTxPage(); }
        });
        byId('next-page').addEventListener('click', function () {
            if (txState.page < txState.totalPages - 1) { txState.page++; loadTxPage(); }
        });
    }

    function loadTxPage() {
        api.get('/api/admin/transactions?page=' + txState.page + '&size=' + txState.size).then(function (page) {
            var tbody = byId('tx-body');
            tbody.innerHTML = '';
            txState.totalPages = page.totalPages;
            txState.total = page.totalElements;
            if (!page.transactions || !page.transactions.length) {
                tbody.innerHTML = '<tr><td colspan="7" class="empty">No transactions yet.</td></tr>';
            } else {
                page.transactions.forEach(function (tx) {
                    tbody.insertAdjacentHTML('beforeend',
                        '<tr>'
                        + '<td>' + KB.escapeHtml(tx.referenceNumber) + '</td>'
                        + '<td>' + KB.typeBadge(tx.transactionType) + '</td>'
                        + '<td>' + (tx.accountId || '') + (tx.relatedAccountId ? ' → ' + tx.relatedAccountId : '') + '</td>'
                        + '<td class="t-right">' + KB.money(tx.amount) + '</td>'
                        + '<td class="t-right">' + KB.money(tx.balanceBefore) + '</td>'
                        + '<td class="t-right">' + KB.money(tx.balanceAfter) + '</td>'
                        + '<td>' + KB.escapeHtml(tx.createdAt ? tx.createdAt.replace('T', ' ').slice(0, 16) : '') + '</td>'
                        + '</tr>');
                });
            }
            byId('page-info').textContent = 'Page ' + (txState.page + 1) + ' of ' + Math.max(txState.totalPages, 1)
                + ' · ' + txState.total + ' transactions';
            byId('prev-page').disabled = txState.page <= 0;
            byId('next-page').disabled = txState.page >= txState.totalPages - 1;
        }).catch(showError);
    }

    function currentPathId() {
        var parts = window.location.pathname.split('/').filter(Boolean);
        for (var i = 0; i < parts.length; i++) {
            if (/^\d+$/.test(parts[i])) { return Number(parts[i]); }
        }
        return null;
    }

    function showError(err) {
        KB.showError('msg', err);
    }

    document.addEventListener('DOMContentLoaded', function () {
        var page = document.body.getAttribute('data-page');
        init(page);
    });
})();