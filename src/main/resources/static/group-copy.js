function fallbackCopyText(text) {
  const textArea = document.createElement('textarea');
  textArea.value = text;
  textArea.setAttribute('readonly', '');
  textArea.style.position = 'fixed';
  textArea.style.opacity = '0';
  document.body.append(textArea);
  textArea.select();
  textArea.setSelectionRange(0, textArea.value.length);
  try {
    return document.execCommand('copy');
  } finally {
    textArea.remove();
  }
}

async function copyGroupJoinId(joinId, status) {
  status.textContent = '';
  if (!joinId) {
    status.textContent = '参加IDを取得できませんでした';
    return;
  }

  try {
    if (navigator.clipboard?.writeText) {
      try {
        await navigator.clipboard.writeText(joinId);
      } catch {
        if (!fallbackCopyText(joinId)) throw new Error('コピーに失敗しました');
      }
    } else if (!fallbackCopyText(joinId)) {
      throw new Error('コピーに失敗しました');
    }
    status.textContent = '参加IDをコピーしました';
  } catch {
    status.textContent = '参加IDをコピーできませんでした';
  }
}

export function initializeGroupCopy() {
  const joinIdElement = document.querySelector('#group-join-id');
  const copyButton = document.querySelector('#copy-join-id-button');
  const status = document.querySelector('#copy-join-id-status');
  if (!copyButton || !status) return;

  copyButton.addEventListener('click', () => {
    copyGroupJoinId(joinIdElement?.textContent?.trim(), status);
  });
}
