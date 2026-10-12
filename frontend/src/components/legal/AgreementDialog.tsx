import { useEffect, useRef } from 'react';
import { AgreementDocument, type AgreementKind } from './LegalDocuments';
import '../../styles/legal.css';

const agreementTitles: Record<AgreementKind, string> = {
  all: 'BeautyShelf 약관',
  terms: 'BeautyShelf 이용약관',
  collection: '개인정보 수집·이용 동의',
  marketing: '마케팅 정보 수신 동의',
};

type AgreementDialogProps = {
  kind: AgreementKind;
  accountType: 'LOCAL' | 'KAKAO';
  onClose: () => void;
};

export function AgreementDialog({ kind, accountType, onClose }: AgreementDialogProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const closeRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog || dialog.open) return;
    if (typeof dialog.showModal === 'function') dialog.showModal();
    else dialog.setAttribute('open', '');
    closeRef.current?.focus();
  }, []);

  return (
    <dialog
      aria-labelledby="agreement-dialog-title"
      className="agreement-dialog"
      onClick={(event) => { if (event.target === event.currentTarget) onClose(); }}
      onClose={onClose}
      ref={dialogRef}
    >
      <div className="agreement-dialog__panel">
        <div className="agreement-dialog__header">
          <div><span>BeautyShelf</span><h2 id="agreement-dialog-title">{agreementTitles[kind]}</h2></div>
          <button aria-label="문서 닫기" onClick={onClose} ref={closeRef} type="button">닫기</button>
        </div>
        <div className="agreement-dialog__body"><AgreementDocument kind={kind} accountType={accountType} /></div>
        {kind === 'all' && <div className="agreement-dialog__footer"><button onClick={onClose} type="button">확인</button></div>}
      </div>
    </dialog>
  );
}
