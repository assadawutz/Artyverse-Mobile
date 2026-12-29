package com.example.engine

import com.example.data.StudioFileEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates and parses results for the hidden headless WebView JS test runner.
 * Executes real React component mounting (via Babel + ReactDOM) and real JS assertions
 * inside custom *.spec.ts / *.test.ts files with full MockDb fetch interception.
 */
object HeadlessJsTestRunner {

    fun buildHarnessHtml(
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): String {
        val appFile = files.firstOrNull { it.path.equals("App.tsx", true) || it.path.equals("src/App.tsx", true) }
            ?: files.firstOrNull { it.path.endsWith(".tsx", true) || it.path.endsWith(".jsx", true) }
        val specFiles = files.filter {
            it.path.contains(".spec.", true) || it.path.contains(".test.", true)
        }

        val vfsJson = JSONObject().apply {
            files.filter { it.category != "backend" && !it.path.contains(".env", true) }.forEach { f ->
                put(f.path, f.content)
            }
        }.toString().replace("</script", "<\\/script", ignoreCase = true)

        val specArrayJson = JSONArray().apply {
            specFiles.forEach { sf ->
                put(JSONObject().apply {
                    put("path", sf.path)
                    put("content", sf.content)
                })
            }
        }.toString().replace("</script", "<\\/script", ignoreCase = true)

        val mockDbJson = JSONObject().apply {
            mockDb.forEach { (k, v) -> put(k, v) }
        }.toString().replace("</script", "<\\/script", ignoreCase = true)

        val escapedAppPath = JSONObject.quote(appFile?.path ?: "App.tsx")
        val guardedRoutesJson = SandboxBuilder.buildGuardedRoutesJson(files)

        return """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <script crossorigin src="https://unpkg.com/react@18/umd/react.production.min.js"></script>
  <script crossorigin src="https://unpkg.com/react-dom@18/umd/react-dom.production.min.js"></script>
  <script src="https://unpkg.com/@babel/standalone/babel.min.js"></script>
</head>
<body>
  <div id="test-root"></div>
  <script>
    (function() {
      var VFS = $vfsJson;
      var SPECS = $specArrayJson;
      var RAW_DB = $mockDbJson;
      var MOCK_DB = {};
      var GUARDED_ROUTES = $guardedRoutesJson;
      var APP_PATH = $escapedAppPath;
      var RESULTS = [];

      Object.keys(RAW_DB).forEach(function(k) {
        try { MOCK_DB[k] = JSON.parse(RAW_DB[k]); } catch (e) { MOCK_DB[k] = []; }
      });

      function reportResults() {
        try {
          if (window.ArtyTestBridge && typeof window.ArtyTestBridge.onResults === 'function') {
            window.ArtyTestBridge.onResults(JSON.stringify(RESULTS));
          }
        } catch (e) {}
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

      function stripTypes(code) {
        return stripInterfacesBalanced(
          code.replace(/import\s+type\s+[\s\S]*?from\s+['"][^'"]+['"];?/g, '')
        ).replace(/export\s+type\s+\w+\s*=[^;]+;/g, '');
      }

      function findGuardedRule(method, colKey, hasItemId) {
        return GUARDED_ROUTES.find(function(r) {
          return r.method === method && r.basePath === colKey && r.hasId === hasItemId;
        }) || null;
      }

      function simulateFetch(method, url, authHeader) {
        var clean = String(url || '').replace(/^\/+/, '').split('?')[0];
        var parts = clean.split('/');
        var colKey = parts.length >= 2 ? (parts[0] + '/' + parts[1]) : clean;
        var itemId = parts.length >= 3 ? parts[2] : null;
        var arr = Array.isArray(MOCK_DB[colKey]) ? MOCK_DB[colKey] : [];
        var verb = String(method || 'GET').toUpperCase();
        var guardRule = findGuardedRule(verb, colKey, !!itemId);
        if (guardRule && !authHeader) {
          return { status: 401, data: { statusCode: 401, error: 'Unauthorized', message: guardRule.guardName } };
        }
        var status = 200;
        var data = arr;
        if (verb === 'GET') {
          if (itemId) {
            var found = arr.find(function(r) { return r && r.id === itemId; });
            if (found) { data = found; } else { status = 404; data = { statusCode: 404 }; }
          }
        } else if (verb === 'POST') {
          status = 201; data = { id: 'js_tmp' };
        } else if ((verb === 'PATCH' || verb === 'PUT' || verb === 'DELETE') && itemId) {
          var existing = arr.find(function(r) { return r && r.id === itemId; });
          if (!existing) { status = 404; data = { statusCode: 404 }; }
        }
        return { status: status, data: data };
      }

      window.fetch = async function(input, init) {
        var url = typeof input === 'string' ? input : (input && input.url ? input.url : '');
        if (url.indexOf('/api/') === 0 || url.indexOf('api/') === 0) {
          var auth = init && init.headers && (init.headers.Authorization || init.headers.authorization);
          var res = simulateFetch((init && init.method) || 'GET', url, auth);
          return new Response(JSON.stringify(res.data), { status: res.status, headers: { 'Content-Type': 'application/json' } });
        }
        return new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } });
      };

      function createExpect(actual) {
        return {
          toBe: function(expected) {
            if (actual !== expected) throw new Error('Expected ' + JSON.stringify(actual) + ' to be ' + JSON.stringify(expected));
          },
          toEqual: function(expected) {
            var a = JSON.stringify(actual);
            var b = JSON.stringify(expected);
            if (a !== b) throw new Error('Expected ' + a + ' to equal ' + b);
          },
          toContain: function(needle) {
            var ok = Array.isArray(actual)
              ? actual.indexOf(needle) >= 0
              : String(actual).indexOf(String(needle)) >= 0;
            if (!ok) throw new Error('Expected ' + JSON.stringify(actual) + ' to contain ' + JSON.stringify(needle));
          },
          toBeTruthy: function() {
            if (!actual) throw new Error('Expected ' + JSON.stringify(actual) + ' to be truthy');
          },
          toBeFalsy: function() {
            if (actual) throw new Error('Expected ' + JSON.stringify(actual) + ' to be falsy');
          },
          toBeDefined: function() {
            if (typeof actual === 'undefined') throw new Error('Expected value to be defined');
          },
          toBeGreaterThan: function(n) {
            if (!(Number(actual) > Number(n))) throw new Error('Expected ' + actual + ' > ' + n);
          }
        };
      }

      function addResult(id, suiteName, name, category, status, durationMs, detail, sourceFile, trace) {
        RESULTS.push({
          id: id,
          suiteName: suiteName,
          name: name,
          category: category,
          status: status,
          durationMs: Math.max(1, Math.round(durationMs)),
          assertionDetail: detail || '',
          sourceFile: sourceFile || '',
          failureTrace: trace || ''
        });
      }

      async function runAll() {
        if (typeof Babel === 'undefined' || typeof React === 'undefined' || typeof ReactDOM === 'undefined') {
          addResult(
            'js_runtime_missing',
            'Headless JS Runtime',
            'React/Babel runtime available for live JS tests',
            'REACT',
            'SKIP',
            1,
            'Runtime scripts not cached yet — connect once or tap PREFETCH CACHE in Preview',
            APP_PATH,
            ''
          );
          reportResults();
          return;
        }

        // 1. Live React component transpile & mount smoke test
        var t0 = performance.now();
        try {
          var appCode = VFS[APP_PATH];
          if (!appCode) throw new Error('Missing entry component ' + APP_PATH);
          var moduleCache = {};
          function localRequire(id) {
            if (id === 'react') return React;
            if (id === 'react-dom' || id === 'react-dom/client') return ReactDOM;
            var cleanId = id.replace(/^\.\//, '');
            var candidates = [cleanId, cleanId + '.ts', cleanId + '.tsx', cleanId + '.js', cleanId + '.jsx'];
            var key = candidates.find(function(c) { return Object.prototype.hasOwnProperty.call(VFS, c); });
            if (!key) {
              // Lightweight proxy stub for external esm.sh packages during headless test
              return new Proxy({}, { get: function(_, p) { return function Stub() { return null; }; } });
            }
            if (moduleCache[key]) return moduleCache[key].exports;
            var mod = { exports: {} };
            moduleCache[key] = mod;
            var tr = Babel.transform(stripTypes(VFS[key]), {
              filename: key,
              presets: ['react', 'typescript'],
              plugins: ['transform-modules-commonjs']
            }).code;
            new Function('require', 'module', 'exports', 'React', 'ReactDOM', tr)(localRequire, mod, mod.exports, React, ReactDOM);
            return mod.exports;
          }

          var entryMod = { exports: {} };
          var compiled = Babel.transform(stripTypes(appCode), {
            filename: APP_PATH,
            presets: ['react', 'typescript'],
            plugins: ['transform-modules-commonjs']
          }).code;
          new Function('require', 'module', 'exports', 'React', 'ReactDOM', compiled)(localRequire, entryMod, entryMod.exports, React, ReactDOM);

          var Comp = entryMod.exports.default || entryMod.exports.App || entryMod.exports;
          if (typeof Comp !== 'function') throw new Error('Default export is not a React component function');

          var mountEl = document.getElementById('test-root');
          mountEl.innerHTML = '';
          var root = ReactDOM.createRoot(mountEl);
          root.render(React.createElement(Comp));

          await new Promise(function(resolve) { setTimeout(resolve, 120); });
          var htmlLen = mountEl.innerHTML.length;
          var textPreview = (mountEl.textContent || '').trim().slice(0, 60);
          root.unmount();

          if (htmlLen === 0) throw new Error('Component mounted but rendered empty DOM');
          addResult(
            'js_react_mount',
            'JS Runtime · React',
            'mounts ' + APP_PATH + ' cleanly in headless Chromium DOM',
            'REACT',
            'PASS',
            performance.now() - t0,
            'Rendered ' + htmlLen + ' DOM chars' + (textPreview ? ' ("' + textPreview + '...")' : ''),
            APP_PATH,
            ''
          );
        } catch (err) {
          addResult(
            'js_react_mount',
            'JS Runtime · React',
            'mounts ' + APP_PATH + ' cleanly in headless Chromium DOM',
            'REACT',
            'FAIL',
            performance.now() - t0,
            err && err.message ? err.message : String(err),
            APP_PATH,
            err && err.stack ? String(err.stack).slice(0, 500) : ''
          );
        }

        // 2. Real JS execution of custom *.spec.ts / *.test.ts suites
        for (var s = 0; s < SPECS.length; s++) {
          var spec = SPECS[s];
          var queue = [];
          var currentSuite = spec.path;
          var describeFn = function(label, fn) {
            var prev = currentSuite;
            currentSuite = label || spec.path;
            try { fn(); } finally { currentSuite = prev; }
          };
          var itFn = function(name, fn) {
            queue.push({ suite: currentSuite, name: name, fn: fn });
          };
          var expectStatusFn = function(method, url, expected) {
            var r = simulateFetch(method, url);
            if (r.status !== expected) {
              throw new Error(method + ' ' + url + ' expected HTTP ' + expected + ', got ' + r.status);
            }
          };
          var expectFileContainsFn = function(path, needle) {
            var targetKey = Object.keys(VFS).find(function(k) { return k.toLowerCase() === String(path).toLowerCase(); });
            if (!targetKey) throw new Error('File not found in VFS: ' + path);
            if (String(VFS[targetKey]).indexOf(String(needle)) < 0) {
              throw new Error('Expected ' + targetKey + ' to contain "' + needle + '"');
            }
          };

          try {
            var specCode = Babel.transform(stripTypes(spec.content), {
              filename: spec.path,
              presets: ['typescript']
            }).code;
            var specRunner = new Function(
              'describe', 'it', 'test', 'expect', 'expectStatus', 'expectFileContains',
              specCode
            );
            specRunner(describeFn, itFn, itFn, createExpect, expectStatusFn, expectFileContainsFn);

            for (var q = 0; q < queue.length; q++) {
              var tc = queue[q];
              var ts = performance.now();
              try {
                var maybePromise = tc.fn();
                if (maybePromise && typeof maybePromise.then === 'function') {
                  await maybePromise;
                }
                addResult(
                  'js_spec_' + s + '_' + q,
                  'JS Runtime · ' + tc.suite,
                  tc.name,
                  'CUSTOM',
                  'PASS',
                  performance.now() - ts,
                  'JS assertion executed & passed',
                  spec.path,
                  ''
                );
              } catch (tcErr) {
                addResult(
                  'js_spec_' + s + '_' + q,
                  'JS Runtime · ' + tc.suite,
                  tc.name,
                  'CUSTOM',
                  'FAIL',
                  performance.now() - ts,
                  tcErr && tcErr.message ? tcErr.message : String(tcErr),
                  spec.path,
                  tcErr && tcErr.stack ? String(tcErr.stack).slice(0, 500) : ''
                );
              }
            }
          } catch (parseErr) {
            addResult(
              'js_spec_compile_' + s,
              'JS Runtime · ' + spec.path,
              'compiles and executes ' + spec.path,
              'CUSTOM',
              'FAIL',
              1,
              parseErr && parseErr.message ? parseErr.message : String(parseErr),
              spec.path,
              parseErr && parseErr.stack ? String(parseErr.stack).slice(0, 500) : ''
            );
          }
        }

        reportResults();
      }

      runAll();
    })();
  </script>
</body>
</html>"""
    }

    fun parseResultsJson(rawJson: String): List<TestCaseResult> {
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val category = runCatching {
                        TestSuiteCategory.valueOf(obj.optString("category", "REACT"))
                    }.getOrDefault(TestSuiteCategory.REACT)
                    val status = runCatching {
                        TestStatus.valueOf(obj.optString("status", "PASS"))
                    }.getOrDefault(TestStatus.PASS)
                    add(
                        TestCaseResult(
                            id = obj.optString("id", "js_$i"),
                            suiteName = obj.optString("suiteName", "JS Runtime"),
                            name = obj.optString("name", "JS assertion"),
                            category = category,
                            status = status,
                            durationMs = obj.optLong("durationMs", 1L).coerceAtLeast(1L),
                            assertionDetail = obj.optString("assertionDetail", ""),
                            sourceFile = obj.optString("sourceFile", "App.tsx"),
                            failureTrace = obj.optString("failureTrace", ""),
                            isJsRuntime = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
