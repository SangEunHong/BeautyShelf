import assert from 'node:assert/strict';
import test from 'node:test';
import {
  clearKakaoOAuthState,
  consumeKakaoOAuthState,
  saveKakaoOAuthState,
} from '../src/auth/kakaoOAuthState.ts';

function storage() {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  };
}

test('matching state is accepted once and removed', () => {
  const tab = storage();
  saveKakaoOAuthState('state-a', tab);

  assert.equal(consumeKakaoOAuthState('state-a', tab), true);
  assert.equal(consumeKakaoOAuthState('state-a', tab), false);
});

test('missing callback state rejects and clears the expected state', () => {
  const tab = storage();
  saveKakaoOAuthState('state-a', tab);

  assert.equal(consumeKakaoOAuthState(null, tab), false);
  assert.equal(consumeKakaoOAuthState('state-a', tab), false);
});

test('missing stored state rejects callback', () => {
  assert.equal(consumeKakaoOAuthState('state-a', storage()), false);
});

test('mismatched state rejects and consumes the pending attempt', () => {
  const tab = storage();
  saveKakaoOAuthState('state-a', tab);

  assert.equal(consumeKakaoOAuthState('attacker-state', tab), false);
  assert.equal(consumeKakaoOAuthState('state-a', tab), false);
});

test('a retry replaces the old pending state', () => {
  const tab = storage();
  saveKakaoOAuthState('state-a', tab);
  clearKakaoOAuthState(tab);
  saveKakaoOAuthState('state-b', tab);

  assert.equal(consumeKakaoOAuthState('state-a', tab), false);
  saveKakaoOAuthState('state-b', tab);
  assert.equal(consumeKakaoOAuthState('state-b', tab), true);
});
