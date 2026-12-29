package com.example.engine

import com.example.data.StudioFileEntity
import org.json.JSONArray
import org.json.JSONObject

object SandboxBuilder {
    private val BARE_IMPORT_REGEX = Regex(
        """import\s+(?:type\s+)?(?:[\s\S]*?\s+from\s+)?['"]([^'".\/][^'"]*)['"]"""
    )

    fun extractBarePackages(files: List<StudioFileEntity>): List<String> {
        val pkgs = linkedSetOf<String>()
        val builtins = setOf("react", "react-dom", "react-dom/client", "react/jsx-runtime", "class-validator", "@nestjs/common")
        for (f in files) {
            if (f.category == "backend") continue
            BARE_IMPORT_REGEX.findAll(f.content).forEach { m ->
                val raw = m.groupValues[1].trim()
                if (raw.isNotBlank() && raw !in builtins && !raw.startsWith("http")) {
                    pkgs.add(raw)
                }
            }
        }
        return pkgs.toList()
    }

    fun buildHtmlDocument(
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>,
        offlineCacheEnabled: Boolean,
        bearerToken: String = ""
    ): String {
        val indexHtml = files.firstOrNull { it.path.equals("index.html", true) }?.content ?: ""
        val stylesCss = files.filter { it.path.endsWith(".css", true) }.joinToString("\n") { it.content }
        val appFile = files.firstOrNull { it.path.equals("App.tsx", true) || it.path.equals("src/App.tsx", true) }
            ?: files.firstOrNull { it.path.endsWith(".tsx", true) || it.path.endsWith(".jsx", true) }

        val barePackages = extractBarePackages(files)
        val importMapEntries = linkedMapOf(
            "react" to "https://esm.sh/react@18.3.1",
            "react-dom" to "https://esm.sh/react-dom@18.3.1",
            "react-dom/client" to "https://esm.sh/react-dom@18.3.1/client"
        )
        barePackages.forEach { pkg ->
            importMapEntries[pkg] = "https://esm.sh/$pkg"
        }
        val importMapJson = JSONObject().apply {
            put("imports", JSONObject(importMapEntries as Map<*, *>))
        }.toString().replace("\\/", "/").replace("</script", "<\\/script", ignoreCase = true)

        // Build virtual FS map for local relative imports (stripped of backend files for safety)
        val frontendFilesJson = JSONObject().apply {
            files.filter { it.category != "backend" && !it.path.contains(".env", true) }.forEach { f ->
                put(f.path, f.content)
            }
        }.toString().replace("</script", "<\\/script", ignoreCase = true)

        val mockDbJson = JSONObject().apply {
            mockDb.forEach { (k, v) -> put(k, v) }
        }.toString().replace("</script", "<\\/script", ignoreCase = true)

        val title = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
            .find(indexHtml)?.groupValues?.getOrNull(1) ?: "ARTYVERSE Omni Sandbox"

        val bodyInner = Regex("<body[^>]*>([\\s\\S]*?)</body>", RegexOption.IGNORE_CASE)
            .find(indexHtml)?.groupValues?.getOrNull(1) ?: "<div id=\"root\"></div>"

        val escapedAppPath = JSONObject.quote(appFile?.path ?: "App.tsx")
        val escapedBearer = JSONObject.quote(bearerToken)
        val cacheFlag = if (offlineCacheEnabled) "true" else "false"
        val guardedRoutesJson = buildGuardedRoutesJson(files)

        return """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$title</title>
  <script type="importmap">$importMapJson</script>
  <script src="https://cdn.tailwindcss.com"></script>
  <script crossorigin src="https://unpkg.com/react@18/umd/react.production.min.js"></script>
  <script crossorigin src="https://unpkg.com/react-dom@18/umd/react-dom.production.min.js"></script>
  <script src="https://unpkg.com/@babel/standalone/babel.min.js"></script>
  <style>
    html, body { margin: 0; padding: 0; background: #070709; color: #F5F5F5; min-height: 100vh; }
    * { box-sizing: border-box; }
    $stylesCss
  </style>
</head>
<body class="bg-[#070709] text-[#F5F5F5] min-h-screen">
  $bodyInner
  <script>
    (function() {
      var OFFLINE_CACHE = $cacheFlag;
      var DEFAULT_BEARER = $escapedBearer;
      var VFS = $frontendFilesJson;
      var MOCK_DB = {};
      var RAW_DB = $mockDbJson;
      var GUARDED_ROUTES = $guardedRoutesJson;

      function findGuardedRule(method, colKey, hasItemId) {
        return GUARDED_ROUTES.find(function(r) {
          return r.method === method && r.basePath === colKey && r.hasId === hasItemId;
        }) || null;
      }

      Object.keys(RAW_DB).forEach(function(k) {
        try { MOCK_DB[k] = JSON.parse(RAW_DB[k]); } catch (e) { MOCK_DB[k] = []; }
      });

      function sendBridge(type, payload) {
        try {
          if (window.ArtyBridge && typeof window.ArtyBridge.onMessage === 'function') {
            window.ArtyBridge.onMessage(JSON.stringify({ type: type, payload: payload, ts: Date.now() }));
          } else if (window.parent && window.parent !== window) {
            window.parent.postMessage({ source: 'artyverse-sandbox', type: type, payload: payload, ts: Date.now() }, '*');
          }
        } catch (e) {}
      }

      function serializeArg(a) {
        if (typeof a === 'string') return a;
        try { return JSON.stringify(a, null, 2); } catch (e) { return String(a); }
      }

      ['log', 'info', 'warn', 'error'].forEach(function(lvl) {
        var orig = console[lvl] ? console[lvl].bind(console) : function() {};
        console[lvl] = function() {
          var args = Array.prototype.slice.call(arguments);
          var msg = args.map(serializeArg).join(' ');
          sendBridge('console', { level: lvl === 'error' ? 'ERR' : lvl.toUpperCase(), message: msg, source: $escapedAppPath });
          orig.apply(console, args);
        };
      });

      window.addEventListener('error', function(ev) {
        sendBridge('console', {
          level: 'ERR',
          message: ev.message || 'Uncaught Runtime Error',
          detail: (ev.error && ev.error.stack) ? ev.error.stack : (ev.filename + ':' + ev.lineno),
          source: $escapedAppPath
        });
      });

      window.addEventListener('unhandledrejection', function(ev) {
        var reason = ev.reason;
        sendBridge('console', {
          level: 'ERR',
          message: 'Unhandled Promise Rejection: ' + (reason && reason.message ? reason.message : String(reason)),
          detail: reason && reason.stack ? reason.stack : '',
          source: $escapedAppPath
        });
      });

      // Route /api/* fetches into the local MockDb + NestJS-compatible interceptor + Network Recorder
      var origFetch = window.fetch ? window.fetch.bind(window) : null;
      window.fetch = async function(input, init) {
        var url = typeof input === 'string' ? input : (input && input.url ? input.url : '');
        if (url.indexOf('/api/') === 0 || url.indexOf('api/') === 0) {
          var tStart = (typeof performance !== 'undefined' && performance.now) ? performance.now() : Date.now();
          var method = ((init && init.method) || 'GET').toUpperCase();
          var clean = url.replace(/^\/+/, '').split('?')[0];
          var parts = clean.split('/');
          var colKey = parts.length >= 2 ? (parts[0] + '/' + parts[1]) : clean;
          var itemId = parts.length >= 3 ? parts[2] : null;
          var reqBodyRaw = (init && init.body) ? (typeof init.body === 'string' ? init.body : JSON.stringify(init.body)) : '';
          var bodyObj = null;
          if (init && init.body) {
            try { bodyObj = typeof init.body === 'string' ? JSON.parse(init.body) : init.body; } catch (e) {}
          }
          var arr = Array.isArray(MOCK_DB[colKey]) ? MOCK_DB[colKey] : [];
          var status = 200;
          var data = arr;
          var auth = (init && init.headers && (init.headers.Authorization || init.headers.authorization)) || DEFAULT_BEARER;
          var guardRule = findGuardedRule(method, colKey, !!itemId);

          if (guardRule && !auth) {
            status = 401;
            data = { statusCode: 401, error: 'Unauthorized', message: guardRule.guardName + ' blocked ' + method + ' /' + clean };
          } else if (method === 'GET') {
            if (itemId) {
              data = arr.find(function(r) { return r && r.id === itemId; }) || { statusCode: 404, message: 'Not found' };
              status = data.statusCode === 404 ? 404 : 200;
            } else {
              data = arr;
            }
          } else if (method === 'POST') {
            var created = Object.assign({ id: colKey.slice(-1) + '_' + Math.random().toString(36).slice(2, 7) }, bodyObj || {});
            arr.push(created);
            MOCK_DB[colKey] = arr;
            status = 201;
            data = created;
            sendBridge('db_sync', { collectionKey: colKey, recordsJson: JSON.stringify(arr, null, 2) });
          } else if ((method === 'PATCH' || method === 'PUT') && itemId) {
            var idx = arr.findIndex(function(r) { return r && r.id === itemId; });
            if (idx >= 0) {
              arr[idx] = Object.assign({}, arr[idx], bodyObj || {});
              MOCK_DB[colKey] = arr;
              data = arr[idx];
              sendBridge('db_sync', { collectionKey: colKey, recordsJson: JSON.stringify(arr, null, 2) });
            } else { status = 404; data = { statusCode: 404, message: 'Not found' }; }
          } else if (method === 'DELETE' && itemId) {
            var next = arr.filter(function(r) { return r && r.id !== itemId; });
            if (next.length !== arr.length) {
              MOCK_DB[colKey] = next;
              data = { deleted: true, id: itemId };
              sendBridge('db_sync', { collectionKey: colKey, recordsJson: JSON.stringify(next, null, 2) });
            } else { status = 404; data = { statusCode: 404, message: 'Not found' }; }
          }
          var tEnd = (typeof performance !== 'undefined' && performance.now) ? performance.now() : Date.now();
          var respJson = JSON.stringify(data, null, 2);
          sendBridge('network', {
            method: method,
            url: '/' + clean,
            status: status,
            latencyMs: Math.max(1, Math.round(tEnd - tStart)),
            requestBody: reqBodyRaw,
            responseBody: respJson.slice(0, 4000),
            headers: {
              'Content-Type': 'application/json',
              'X-Artyverse-Engine': 'SandboxFetchInterceptor'
            }
          });
          sendBridge('console', { level: status >= 400 ? 'WARN' : 'INFO', message: '[API] ' + method + ' /' + clean + ' → ' + status, source: 'NestInterceptor' });
          return new Response(JSON.stringify(data), { status: status, headers: { 'Content-Type': 'application/json' } });
        }
        if (origFetch) return origFetch(input, init);
        throw new Error('Network fetch unavailable');
      };

      function showFallback(errMsg) {
        var root = document.getElementById('root');
        if (!root) return;
        root.innerHTML =
          '<div style="padding:20px;font-family:monospace;color:#F5F5F5;border:1px solid #FF3B30;margin:16px;background:#101116;">' +
          '<div style="color:#FF3B30;font-size:11px;letter-spacing:0.15em;margin-bottom:8px;">SANDBOX COMPILE ERROR</div>' +
          '<pre style="white-space:pre-wrap;font-size:12px;margin:0;color:#F5F5F5;">' + errMsg.replace(/</g, '&lt;') + '</pre></div>';
      }

      function stripInterfacesBalanced(src) {
        var out = '';
        var i = 0;
        var re = /(?:export\s+)?interface\s+\w+(?:\s+extends\s+[^{]+)?\{/g;
        while (i < src.length) {
          re.lastIndex = i;
          var m = re.exec(src);
          if (!m) { out += src.slice(i); break; }
          out += src.slice(i, m.index);
          var pos = m.index + m[0].length;
          var depth = 1;
          var inS = false, inD = false, inB = false, esc = false;
          while (pos < src.length && depth > 0) {
            var ch = src[pos];
            if (esc) { esc = false; pos++; continue; }
            if ((inS || inD || inB) && ch === '\\') { esc = true; pos++; continue; }
            if (!inS && !inD && !inB && ch === '/' && src[pos + 1] === '/') {
              while (pos < src.length && src[pos] !== '\n') pos++;
              continue;
            }
            if (!inS && !inD && !inB && ch === '/' && src[pos + 1] === '*') {
              pos += 2;
              while (pos < src.length - 1 && !(src[pos] === '*' && src[pos + 1] === '/')) pos++;
              pos += 2;
              continue;
            }
            if (ch === "'" && !inD && !inB) inS = !inS;
            else if (ch === '"' && !inS && !inB) inD = !inD;
            else if (ch === '`' && !inS && !inD) inB = !inB;
            else if (!inS && !inD && !inB) {
              if (ch === '{') depth++;
              else if (ch === '}') depth--;
            }
            pos++;
          }
          i = pos;
        }
        return out;
      }

      function stripTypeOnlyImportsAndExports(code) {
        return stripInterfacesBalanced(
          code.replace(/import\s+type\s+[\s\S]*?from\s+['"][^'"]+['"];?/g, '')
        ).replace(/export\s+type\s+\w+\s*=[^;]+;/g, '');
      }

      function mountApp() {
        var appCode = VFS[$escapedAppPath];
        if (!appCode) {
          showFallback('No entry TSX/JSX component found in Virtual FS.');
          return;
        }
        if (typeof Babel === 'undefined' || typeof React === 'undefined' || typeof ReactDOM === 'undefined') {
          // Offline / CDN unreachable fallback renderer showing Virtual FS telemetry
          var rootEl = document.getElementById('root');
          var users = Array.isArray(MOCK_DB['api/users']) ? MOCK_DB['api/users'] : [];
          var tasks = Array.isArray(MOCK_DB['api/tasks']) ? MOCK_DB['api/tasks'] : [];
          if (rootEl) {
            rootEl.innerHTML =
              '<div style="padding:20px;font-family:monospace;background:#070709;color:#F5F5F5;min-height:100vh;">' +
              '<div style="border:1px solid #22242C;padding:16px;margin-bottom:12px;display:flex;justify-content:space-between;align-items:center;">' +
              '<div><div style="font-size:10px;letter-spacing:0.2em;color:#CCFF00;">OMNI-ENGINE v3.0 // OFFLINE MODE</div>' +
              '<div style="font-size:18px;font-weight:700;margin-top:4px;">ARTYVERSE WORKSPACE</div></div>' +
              '<span style="border:1px solid #CCFF00;padding:4px 8px;font-size:10px;color:#CCFF00;">LOCAL SHELL</span></div>' +
              '<div style="border:1px solid #F59E0B;padding:10px;font-size:11px;color:#F59E0B;margin-bottom:12px;">CDN runtime unavailable (offline). Showing live MockDb fallback render.</div>' +
              '<div style="border:1px solid #22242C;background:#101116;padding:14px;margin-bottom:12px;">' +
              '<div style="font-size:11px;color:#8A8F98;margin-bottom:8px;">GET /api/users (' + users.length + ')</div>' +
              users.map(function(u) { return '<div style="border-top:1px solid #22242C;padding:6px 0;display:flex;justify-content:space-between;font-size:12px;"><span>' + u.name + '</span><span style="color:#CCFF00;">' + u.role + '</span></div>'; }).join('') +
              '</div><div style="border:1px solid #22242C;background:#101116;padding:14px;">' +
              '<div style="font-size:11px;color:#8A8F98;margin-bottom:8px;">GET /api/tasks (' + tasks.length + ')</div>' +
              tasks.map(function(t) { return '<div style="border-top:1px solid #22242C;padding:6px 0;display:flex;justify-content:space-between;font-size:12px;"><span>' + t.title + '</span><span style="color:#38BDF8;">' + t.priority + '</span></div>'; }).join('') +
              '</div></div>';
          }
          sendBridge('console', { level: 'WARN', message: 'Offline fallback active: connect internet to enable Babel + Tailwind + esm.sh', source: 'Sandbox' });
          return;
        }

        try {
          // Preload any bare npm packages declared in importmap via esm.sh before CJS mount
          var barePkgs = ${org.json.JSONArray(barePackages).toString().replace("</script", "<\\/script", ignoreCase = true)};
          var esmCache = {};
          Promise.all(barePkgs.map(function(pkg) {
            return import('https://esm.sh/' + pkg).then(function(mod) {
              esmCache[pkg] = mod;
            }).catch(function(err) {
              sendBridge('console', { level: 'WARN', message: 'esm.sh load skipped for ' + pkg + ': ' + (err && err.message ? err.message : err), source: 'ESM' });
            });
          })).then(function() {
            // Resolve local relative modules + preloaded esm.sh packages into CommonJS registry
            var moduleCache = {};
            function localRequire(id) {
              if (id === 'react') return React;
              if (id === 'react-dom' || id === 'react-dom/client') return ReactDOM;
              if (Object.prototype.hasOwnProperty.call(esmCache, id)) return esmCache[id];
              var cleanId = id.replace(/^\.\//, '');
              var candidates = [cleanId, cleanId + '.ts', cleanId + '.tsx', cleanId + '.js', cleanId + '.jsx'];
              var key = candidates.find(function(c) { return Object.prototype.hasOwnProperty.call(VFS, c); });
              if (!key) throw new Error('Cannot resolve module: ' + id);
              if (moduleCache[key]) return moduleCache[key].exports;
              var mod = { exports: {} };
              moduleCache[key] = mod;
              var transpiled = Babel.transform(stripTypeOnlyImportsAndExports(VFS[key]), {
                filename: key,
                presets: ['react', 'typescript'],
                plugins: ['transform-modules-commonjs']
              }).code;
              var fn = new Function('require', 'module', 'exports', 'React', 'ReactDOM', transpiled);
              fn(localRequire, mod, mod.exports, React, ReactDOM);
              return mod.exports;
            }

            try {
              var entryMod = { exports: {} };
              var cleaned = stripTypeOnlyImportsAndExports(appCode);
              var compiled = Babel.transform(cleaned, {
                filename: $escapedAppPath,
                presets: ['react', 'typescript'],
                plugins: ['transform-modules-commonjs']
              }).code;
              var run = new Function('require', 'module', 'exports', 'React', 'ReactDOM', compiled);
              run(localRequire, entryMod, entryMod.exports, React, ReactDOM);

              var Component = entryMod.exports.default || entryMod.exports.App || entryMod.exports;
              var rootEl = document.getElementById('root');
              if (rootEl && typeof Component === 'function') {
                var root = ReactDOM.createRoot(rootEl);
                root.render(React.createElement(Component));
                sendBridge('console', { level: 'INFO', message: 'Mounted ' + $escapedAppPath + (OFFLINE_CACHE ? ' [CACHE:ON]' : ''), source: 'Sandbox' });
              } else {
                showFallback('Entry file must export a default React component.');
              }
            } catch (innerErr) {
              var innerMsg = innerErr && innerErr.message ? innerErr.message : String(innerErr);
              sendBridge('console', { level: 'ERR', message: innerMsg, detail: innerErr && innerErr.stack ? innerErr.stack : '', source: $escapedAppPath });
              showFallback(innerMsg);
            }
          });
          return;
        } catch (err) {
          var msg = err && err.message ? err.message : String(err);
          sendBridge('console', { level: 'ERR', message: msg, detail: err && err.stack ? err.stack : '', source: $escapedAppPath });
          showFallback(msg);
        }
      }

      if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', mountApp);
      } else {
        mountApp();
      }
    })();
  </script>
</body>
</html>"""
    }

    internal fun buildGuardedRoutesJson(files: List<StudioFileEntity>): String {
        val arr = JSONArray()
        NestJsEngine.parseRoutes(files)
            .filter { it.requiresAuth }
            .forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("method", r.method.uppercase())
                        put("basePath", r.basePath.trim('/'))
                        put("hasId", r.subPath.isNotBlank())
                        put("guardName", r.guardName ?: "JwtAuthGuard")
                    }
                )
            }
        return arr.toString()
            .replace("\\/", "/")
            .replace("</script", "<\\/script", ignoreCase = true)
    }
}
