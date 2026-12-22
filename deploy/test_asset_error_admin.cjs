const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

async function main() {
  const page = fs.readFileSync('src/main/resources/static/assets-admin.html', 'utf8');
  const elements = Object.fromEntries([...page.matchAll(/\bid="([^"]+)"/g)]
    .map(([, id]) => [id, {value: '', textContent: ''}]));
  const uuid = '00000000-0000-4000-a000-000000000053';
  const packet = {revision: 17, artifactSha256: 'b'.repeat(64), dictionary: {repository: 'fixture'}};
  const calls = [];
  let listener, accepted = true;
  for (const [key, value] of Object.entries({
    env: 'uat-a', assetId: 'replica-a', errorPacket: JSON.stringify(packet), errorRevision: '17',
    errorReason: 'incorrect source', key: 'fixture-key', user: 'writer', token: 'fixture-token',
  })) elements[key].value = value;
  vm.runInNewContext(page.match(/<script>([\s\S]+)<\/script>/)[1], {
    URLSearchParams, confirm: () => accepted,
    document: {
      getElementById: id => elements[id], querySelector: () => null,
      addEventListener: (_, handler) => { listener = handler; },
    },
    fetch: async (url, options) => {
      calls.push([url, options]);
      return {ok: true, text: async () => options.method === 'GET' ? '[]' :
        url.includes('/review?') ? '' : JSON.stringify(uuid)};
    },
  });
  async function click(action) {
    assert(page.includes('data-action="' + action + '"'));
    const button = {dataset: {action}, disabled: false};
    await listener({target: {closest: () => button}});
    assert.equal(button.disabled, false);
  }
  await click('errorSubmit');
  assert.equal(elements.errorCandidate.value, uuid);
  assert.deepEqual(JSON.parse(calls[0][1].body), packet);
  assert.equal(calls[0][1].headers['X-Asset-Token'], 'fixture-token');
  await click('errorList');
  accepted = false;
  await click('errorApprove');
  assert.equal(calls.length, 2);
  accepted = true;
  await click('errorApprove');
  await click('errorReject');
  await click('errorRevoke');
  assert.deepEqual(calls.map(([url, request]) => [request.method, url]), [
    ['POST', '/api/assets/replica-a/error-sync?env=uat-a'],
    ['GET', '/api/assets/replica-a/error-sync?env=uat-a'],
    ['POST', '/api/assets/error-sync/' + uuid + '/review?env=uat-a&approve=true'],
    ['POST', '/api/assets/error-sync/' + uuid + '/review?env=uat-a&approve=false'],
    ['POST', '/api/assets/replica-a/error-dictionary/revoke?env=uat-a&revision=17'],
  ]);
  assert.deepEqual(JSON.parse(calls[4][1].body), {reason: 'incorrect source'});
  elements.errorRevision.value = 'invalid';
  await click('errorRevoke');
  assert.equal(calls.length, 5);
  assert.match(elements.result.textContent, /有效修订/);
  console.log('Error dictionary admin page request contracts PASS');
}

main().catch(error => { console.error(error); process.exitCode = 1; });
