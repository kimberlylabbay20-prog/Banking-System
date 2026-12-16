/*
 * K BANK UI - customer pages.
 *
 * Reads the active page from <body data-page>, boots the session, then wires
 * that page to the existing REST API. Validation here is UX sugar only; the
 * backend remains authoritative.
 */
(function () {
    'use strict';

    var api = window.KBApi;
    var KB = window.KB;

    function byId(id) { return document.getElementById(id); }

    function currentPathId() {
        var parts = window.location.pathname.split('/').filter(Boolean);
        for (var i = 0; i < parts.length; i++) {
            if (/^\d+$/.test(parts[i])) { return Number(parts[i]); }
        }
        return null;
    }

    function accountRow(acc) {
        return ''
            + '<tr>'
            + '<td><a href="/accounts/' + acc.id + '">' + KB.escapeHtml(acc.accountNumber) + '</a></td>'
            + '<td>' + KB.typeBadge(acc.accountType) + '</td>'
            + '<td class="t-right">' + KB.money(acc.balance) + '</td>'
            + '<td>' + KB.statusBadge(acc.status) + '</td>'
            + '<td>'
            + '<a class="btn btn-sm btn-outline" href="/accounts/' + acc.id + '">View</a> '
            + '<a class="btn btn-sm btn-outline" href="/accounts/' + acc.id + '/balance">Balance</a> '
            + '<a class="btn btn-sm btn-success" href="/accounts/' + acc.id + '/deposit">Deposit</a> '
            + '<a class="btn btn-sm btn-warning" href="/accounts/' + acc.id + '/withdraw">Withdraw</a>'
            + '</td>'
            + '</tr>';
    }

    function transactionRow(tx) {
        return ''
            + '<tr>'
            + '<td>' + KB.escapeHtml(tx.referenceNumber) + '</td>'
            + '<td>' + KB.typeBadge(tx.transactionType) + '</td>'
            + '<td class="t-right">' + KB.money(tx.amount) + '</td>'
            + '<td class="t-right">' + KB.money(tx.balanceBefore) + '</td>'
            + '<td class="t-right">' + KB.money(tx.balanceAfter) + '</td>'
            + '<td>' + (tx.description ? KB.escapeHtml(tx.description) : '') + '</td>'
            + '<td>' + KB.escapeHtml(tx.createdAt ? tx.createdAt.replace('T', ' ').slice(0, 16) : '') + '</td>'
            + '</tr>';
    }

    // ---- Dashboard -----
    function initDashboard() {
        api.get('/api/accounts').then(function (accounts) {
            byId('accounts-count').textContent = accounts.length;
            var grid = byId('accounts-grid');
            grid.innerHTML = '';
            if (!accounts.length) {
                byId('accounts-grid').innerHTML = '<div class="card"><div class="empty">'
                    + 'You have no accounts yet. Contact an administrator to open one.</div></div>';
                return;
            }
            accounts.forEach(function (acc) {
                var card = document.createElement('div');
                card.className = 'card account-card';
                card.innerHTML = ''
                    + '<div class="acc-number">' + KB.escapeHtml(acc.accountNumber) + '</div>'
                    + '<div>' + KB.typeBadge(acc.accountType) + ' ' + KB.statusBadge(acc.status) + '</div>'
                    + '<div class="acc-balance">' + KB.money(acc.balance) + '</div>'
                    + '<div class="account-actions">'
                    + '<a class="btn btn-sm btn-success" href="/accounts/' + acc.id + '/deposit">Deposit</a>'
                    + '<a class="btn btn-sm btn-warning" href="/accounts/' + acc.id + '/withdraw">Withdraw</a>'
                    + '<a class="btn btn-sm btn-outline" href="/accounts/' + acc.id + '">Details</a>'
                    + '</div>';
                grid.appendChild(card);
            });
        }).catch(function (err) {
            KB.showError('msg', err);
        });
    }

    // ---- Accounts list ----
    function initAccounts() {
        api.get('/api/accounts').then(function (accounts) {
            var tbody = byId('accounts-body');
            tbody.innerHTML = '';
            if (accounts.length === 0) {
                byId('accounts-table-wrap').innerHTML = '<div class="card"><div class="empty">No accounts yet.</div></div>';
                return;
            }
            accounts.forEach(function (acc) {
                tbody.insertAdjacentHTML('beforeend', accountRow(acc));
            });
        }).catch(function (err) {
            KB.showError('msg', err);
        });
    }

    // ---- Account details ----
    function initAccountDetail() {
        var id = currentPathId();
        if (!id) { return; }
        api.get('/api/accounts/' + id).then(function (acc) {
            byId('acc-number').textContent = acc.accountNumber;
            byId('acc-type').textContent = acc.accountType;
            byId('acc-balance').textContent = KB.money(acc.balance);
            byId('acc-status').innerHTML = KB.statusBadge(acc.status);
            var created = byId('acc-created');
            if (created) { created.textContent = acc.createdAt.replace('T', ' ').slice(0, 16); }
            byId('acc-actions').innerHTML = ''
                + '<a class="btn btn-sm btn-success" href="/accounts/' + acc.id + '/deposit">Deposit</a> '
                + '<a class="btn btn-sm btn-warning" href="/accounts/' + acc.id + '/withdraw">Withdraw</a> '
                + '<a class="btn btn-sm btn-outline" href="/transfer?from=' + encodeURIComponent(acc.accountNumber) + '">Transfer</a> '
                + '<a class="btn btn-sm btn-outline" href="/accounts/' + acc.id + '/balance">Balance</a>';
            return api.get('/api/accounts/' + id + '/transactions?page=0&size=10');
        }).then(function (page) {
            var tbody = byId('tx-body');
            tbody.innerHTML = '';
            (page.transactions || []).forEach(function (tx) {
                tbody.insertAdjacentHTML('beforeend', transactionRow(tx));
            });
        }).catch(function (err) {
            KB.showError('msg', err);
        });
    }

    // ---- Balance ----
    function initBalance() {
        var id = currentPathId();
        if (!id) { return; }
        function load() {
            api.get('/api/accounts/' + id + '/balance').then(function (b) {
                byId('balance-value').textContent = KB.money(b.balance);
                byId('balance-number').textContent = b.accountNumber;
            }).catch(function (err) {
                KB.showError('msg', err);
            });
        }
        load();
        var refresh = byId('refresh-balance');
        if (refresh) {
            refresh.addEventListener('click', load);
        }
    }

    // ---- Deposit ----
    function initDeposit() {
        var id = currentPathId();
        if (!id) { return; }
        var form = byId('deposit-form');
        var amountEl = byId('amount');
        var submitBtn = form.querySelector('button[type="submit"]');
        form.addEventListener('submit', function (e) {
            e.preventDefault();
            var amount = amountEl.value.trim();
            if (!amount || Number(amount) <= 0) {
                KB.showMessage('msg', 'warning', 'Invalid amount', 'Enter an amount greater than zero.');
                return;
            }
            submitBtn.disabled = true;
            var payload = { amount: Number(amount) };
            var desc = byId('description').value.trim();
            if (desc) { payload.description = desc; }
            api.post('/api/accounts/' + id + '/deposit', payload).then(function (tx) {
                KB.showMessage('msg', 'success', 'Deposit successful',
                    'Reference: ' + tx.referenceNumber + '\nNew balance: ' + KB.money(tx.balanceAfter));
                amountEl.value = '';
                byId('description').value = '';
            }).catch(function (err) {
                KB.showError('msg', err, 'Deposit failed.');
            }).then(function () {
                submitBtn.disabled = false;
            });
        });
    }

    // ---- Withdraw ----
    function initWithdraw() {
        var id = currentPathId();
        if (!id) { return; }
        var form = byId('withdraw-form');
        var amountEl = byId('amount');
        var submitBtn = form.querySelector('button[type="submit"]');
        form.addEventListener('submit', function (e) {
            e.preventDefault();
            var amount = amountEl.value.trim();
            if (!amount || Number(amount) <= 0) {
                KB.showMessage('msg', 'warning', 'Invalid amount', 'Enter an amount greater than zero.');
                return;
            }
            submitBtn.disabled = true;
            var payload = { amount: Number(amount) };
            var desc = byId('description').value.trim();
            if (desc) { payload.description = desc; }
            api.post('/api/accounts/' + id + '/withdraw', payload).then(function (tx) {
                KB.showMessage('msg', 'success', 'Withdrawal successful',
                    'Reference: ' + tx.referenceNumber + '\nNew balance: ' + KB.money(tx.balanceAfter));
                amountEl.value = '';
                byId('description').value = '';
            }).catch(function (err) {
                KB.showError('msg', err, 'Withdrawal failed.');
            }).then(function () {
                submitBtn.disabled = false;
            });
        });
    }

    // ---- Transfer ----
    function initTransfer() {
        api.get('/api/accounts').then(function (accounts) {
            var sourceSel = byId('source-account');
            sourceSel.innerHTML = '';
            accounts.forEach(function (acc) {
                var opt = document.createElement('option');
                opt.value = acc.accountNumber;
                opt.textContent = acc.accountNumber + ' · ' + acc.accountType + ' · ' + KB.money(acc.balance);
                sourceSel.appendChild(opt);
            });
            var prefill = new URLSearchParams(window.location.search).get('from');
            if (prefill) { sourceSel.value = prefill; }
        });
        var form = byId('transfer-form');
        var submitBtn = form.querySelector('button[type="submit"]');
        form.addEventListener('submit', function (e) {
            e.preventDefault();
            var source = byId('source-account').value;
            var dest = byId('destination-account').value.trim();
            var amount = byId('amount').value.trim();
            if (!source) { KB.showMessage('msg', 'warning', 'Missing source', 'Choose a source account.'); return; }
            if (!dest) { KB.showMessage('msg', 'warning', 'Missing destination', 'Enter the destination account number.'); return; }
            if (source === dest) { KB.showMessage('msg', 'warning', 'Same account', 'Source and destination must differ.'); return; }
            if (!amount || Number(amount) <= 0) { KB.showMessage('msg', 'warning', 'Invalid amount', 'Enter an amount greater than zero.'); return; }

            var confirmMsg = 'Transfer ' + KB.money(Number(amount))
                + '\nFrom: ' + source
                + '\nTo: ' + dest
                + '\n\nProceed with this transfer?';
            if (!window.confirm(confirmMsg)) { return; }

            var payload = {
                sourceAccountNumber: source,
                destinationAccountNumber: dest,
                amount: Number(amount)
            };
            var desc = byId('description').value.trim();
            if (desc) { payload.description = desc; }

            submitBtn.disabled = true;
            api.post('/api/transfers', payload).then(function (res) {
                KB.showMessage('msg', 'success', 'Transfer successful',
                    'Reference (out): ' + res.sourceReferenceNumber +
                    '\nSource new balance: ' + KB.money(res.sourceBalanceAfter) +
                    '\nDestination new balance: ' + KB.money(res.destinationBalanceAfter));
                byId('destination-account').value = '';
                byId('amount').value = '';
                byId('description').value = '';
            }).catch(function (err) {
                KB.showError('msg', err, 'Transfer failed.');
            }).then(function () {
                submitBtn.disabled = false;
            });
        });
    }

    // ---- Transactions history ----
    function initTransactions() {
        var accountSelect = byId('account-select');
        var tbody = byId('tx-body');
        var state = { accountId: null, page: 0, size: 20, totalPages: 0, total: 0, loadedAccounts: false };

        function renderPager() {
            var info = byId('page-info');
            if (info) { info.textContent = 'Page ' + (state.page + 1) + ' of ' + Math.max(state.totalPages, 1) + ' · ' + state.total + ' transactions'; }
            var prev = byId('prev-page');
            var next = byId('next-page');
            if (prev) { prev.disabled = state.page <= 0; }
            if (next) { next.disabled = state.page >= state.totalPages - 1; }
        }

        function loadPage() {
            if (state.accountId === null) { return; }
            api.get('/api/accounts/' + state.accountId + '/transactions?page=' + state.page + '&size=' + state.size)
                .then(function (page) {
                    tbody.innerHTML = '';
                    if (!page.transactions || page.transactions.length === 0) {
                        tbody.innerHTML = '<tr><td colspan="7" class="empty">No transactions yet.</td></tr>';
                    } else {
                        (page.transactions || []).forEach(function (tx) {
                            tbody.insertAdjacentHTML('beforeend', transactionRow(tx));
                        });
                    }
                    state.totalPages = page.totalPages;
                    state.total = page.totalElements;
                    renderPager();
                }).catch(function (err) {
                    KB.showError('msg', err);
                });
        }

        api.get('/api/accounts').then(function (accounts) {
            if (accounts.length === 0) {
                byId('history-wrap').innerHTML = '<div class="card"><div class="empty">No accounts yet.</div></div>';
                return;
            }
            state.loadedAccounts = true;
            accountSelect.innerHTML = '';
            accounts.forEach(function (acc) {
                var opt = document.createElement('option');
                opt.value = acc.id;
                opt.textContent = acc.accountNumber + ' · ' + acc.accountType;
                accountSelect.appendChild(opt);
            });
            state.accountId = Number(accountSelect.value);
            accountSelect.addEventListener('change', function () {
                state.accountId = Number(this.value);
                state.page = 0;
                loadPage();
            });
            loadPage();
        }).catch(function (err) {
            KB.showError('msg', err);
        });

        var prev = byId('prev-page');
        var next = byId('next-page');
        if (prev) { prev.addEventListener('click', function () { if (state.page > 0) { state.page--; loadPage(); } }); }
        if (next) { next.addEventListener('click', function () { if (state.page < state.totalPages - 1) { state.page++; loadPage(); } }); }
    }

    // ---- Profile ----
    function initProfile() {
        api.get('/api/customers/me').then(function (c) {
            byId('firstName').value = c.firstName || '';
            byId('middleName').value = c.middleName || '';
            byId('lastName').value = c.lastName || '';
            byId('phone').value = c.phone || '';
            byId('address').value = c.address || '';
            byId('email').value = c.email || '';
        }).catch(function (err) {
            KB.showError('msg', err);
        });

        var form = byId('profile-form');
        var submitBtn = form.querySelector('button[type="submit"]');
        form.addEventListener('submit', function (e) {
            e.preventDefault();
            var payload = {
                firstName: byId('firstName').value.trim(),
                middleName: byId('middleName').value.trim() || null,
                lastName: byId('lastName').value.trim(),
                phone: byId('phone').value.trim() || null,
                address: byId('address').value.trim() || null
            };
            if (!payload.firstName || !payload.lastName) {
                KB.showMessage('msg', 'warning', 'Incomplete', 'First and last name are required.');
                return;
            }
            submitBtn.disabled = true;
            api.put('/api/customers/me', payload).then(function () {
                KB.showMessage('msg', 'success', 'Profile updated', 'Your profile was saved successfully.');
            }).catch(function (err) {
                KB.showError('msg', err, 'Unable to update profile.');
            }).then(function () {
                submitBtn.disabled = false;
            });
        });
    }

    var booted = false;
    function init(page) {
        if (!booted) {
            booted = true;
            window.KB.boot(false).catch(function () { return; }).then(function () {
                if (page) { initPage(page); }
            });
        }
    }

    function initPage(page) {
        try {
            if (page === 'dashboard') { initDashboard(); }
            else if (page === 'accounts') { initAccounts(); }
            else if (page === 'account-detail') { initAccountDetail(); }
            else if (page === 'balance') { initBalance(); }
            else if (page === 'deposit') { initDeposit(); }
            else if (page === 'withdraw') { initWithdraw(); }
            else if (page === 'transfer') { initTransfer(); }
            else if (page === 'transactions') { initTransactions(); }
            else if (page === 'profile') { initProfile(); }
        } catch (e) {
            /* handler failures surface through the message area */
        }
    }

    document.addEventListener('DOMContentLoaded', function () {
        var page = document.body.getAttribute('data-page');
        init(page);
    });
})();