import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_API_BASE_URL,
  resolveApiBaseUrl,
  buildApiUrl,
} from '../src/utils/apiBase.js'

test('resolveApiBaseUrl 与 buildApiUrl 正确读取环境变量并规整斜杠拼接', () => {
  assert.equal(resolveApiBaseUrl({}), DEFAULT_API_BASE_URL)
  assert.equal(resolveApiBaseUrl({ VITE_API_BASE_URL: '  https://api.starrealm.example/// ' }), 'https://api.starrealm.example')

  assert.equal(buildApiUrl('/files/upload', 'http://127.0.0.1:8080/'), 'http://127.0.0.1:8080/files/upload')
  assert.equal(buildApiUrl('bills/export?token=abc', 'https://api.example.com'), 'https://api.example.com/bills/export?token=abc')
  assert.equal(buildApiUrl('', 'https://api.example.com/'), 'https://api.example.com')
  assert.equal(buildApiUrl('https://cdn.example.com/a.png', 'http://127.0.0.1:8080'), 'https://cdn.example.com/a.png')
})
