import { useEffect, useRef } from 'react';

/** Diálogo modal accesible basado en <dialog>. */
export default function Modal({ title, onClose, children, footer }) {
  const ref = useRef(null);

  useEffect(() => {
    const d = ref.current;
    if (!d.open) d.showModal();
    const handleCancel = (e) => { e.preventDefault(); onClose(); };
    d.addEventListener('cancel', handleCancel);
    return () => d.removeEventListener('cancel', handleCancel);
  }, [onClose]);

  return (
    <dialog ref={ref} aria-labelledby="modal-title" onClick={(e) => e.target === ref.current && onClose()}>
      <div className="dialog-form">
        <header className="dialog-head">
          <h2 id="modal-title">{title}</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Cerrar">✕</button>
        </header>
        <div className="dialog-body">{children}</div>
        {footer && <footer className="dialog-foot">{footer}</footer>}
      </div>
    </dialog>
  );
}
