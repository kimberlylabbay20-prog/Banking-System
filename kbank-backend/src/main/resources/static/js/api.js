/*
 * K BANK UI - thin REST API client.
 *
 * The UI is a consumer of the backend REST API only. No banking business
 * logic lives here; the backend (Spring Services -> JDBC -> PostgreSQL) is the
 * source of truth for authentication, authorization, validation and rules.
 */
(function () {
    'use strict';

    var TOKEN_KEY = 'kbank_token';

    function parseJson(text) {
        if (!text) { return null; }
        try { return JSON.parse(text); } catch (e) { return { message: text }; }
    }

    function apiError(status, data, message) {
        var err = new Error(message || 'Request failed');
        err.status = status;
        err.data = data;
        return err;
    }

    window.KBApi = {
        token: function () {
            return window.localStorage.getItem(TOKEN_KEY);
        },
        setToken: function (t) {
            if (t) { window.localStorage.setItem(TOKEN_KEY, t); } else { this.clearToken(); }
        },
        clearToken: function () {
            window.localStorage.removeItem(TOKEN_KEY);
        },

        request: function (method, path, body) {
            var self = this;
            var headers = {};
            if (body) { headers['Content-Type'] = 'application/json'; }
            var token = this.token();
            if (token) { headers['Authorization'] = 'Bearer ' + token; }

            return window.fetch(path, {
                method: method,
                headers: headers,
                body: body ? JSON.stringify(body) : undefined
            }).then(function (res) {
                return res.text().then(function (text) {
                    var data = parseJson(text);
                    if (res.status === 401) {
                        // Token missing/invalid/expired. Clear it and let the caller
                        // decide how to redirect; never leak internals to the user.
                        self.clearToken();
                        throw apiError(401, data, (data && data.message) || 'Authentication required');
                    }
                    if (!res.ok) {
                        throw apiError(res.status, data, (data && data.message) || ('Request failed (' + res.status + ')'));
                    }
                    return data;
                });
            }).catch(function (e) {
                if (e && e.status) { throw e; }
                // Network-level failure (server unreachable).
                throw apiError(0, null, 'Could not reach the server. Please try again.');
            });
        },

        get: function (path) {
            return this.request('GET', path);
        },
        post: function (path, body) {
            return this.request('POST', path, body);
        },
        put: function (path, body) {
            return this.request('PUT', path, body);
        },
        del: function (path) {
            return this.request('DELETE', path);
        }
    };
})();