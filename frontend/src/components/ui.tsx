import { ReactNode, InputHTMLAttributes, SelectHTMLAttributes, useEffect, useId, useRef } from 'react'
import { X, LoaderCircle, Search, Plus, AlertCircle } from 'lucide-react'

export function PageHeader({ title, subtitle, action }: { title: string; subtitle?: string; action?: ReactNode }) {
  return <div className="page-header"><div><h1>{title}</h1>{subtitle && <p>{subtitle}</p>}</div>{action && <div className="page-actions">{action}</div>}</div>
}
export function Card({ children, className = '' }: { children: ReactNode; className?: string }) { return <section className={`card ${className}`}>{children}</section> }
export function Button({ children, variant = 'primary', onClick, type = 'button', disabled = false, icon, block = false }: { children: ReactNode; variant?: 'primary'|'secondary'|'ghost'|'danger'; onClick?: () => void; type?: 'button'|'submit'; disabled?: boolean; icon?: ReactNode; block?: boolean }) {
  return <button type={type} className={`btn btn-${variant} ${block ? 'btn-block' : ''}`} onClick={onClick} disabled={disabled}>{icon}{children}</button>
}
export function Modal({ title, onClose, children, wide = false }: { title: string; onClose: () => void; children: ReactNode; wide?: boolean }) {
  const titleId = useId()
  const dialogRef = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const previouslyFocused = document.activeElement as HTMLElement | null
    const fn = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', fn)
    // Foco inicial dentro do diálogo (primeiro campo ou o próprio diálogo).
    const focusable = dialogRef.current?.querySelector<HTMLElement>('input, select, textarea, button:not([aria-label="Fechar"])')
    ;(focusable || dialogRef.current)?.focus()
    return () => { window.removeEventListener('keydown', fn); previouslyFocused?.focus?.() }
  }, [onClose])
  return <div className="modal-backdrop" onMouseDown={e => { if (e.target === e.currentTarget) onClose() }}><div ref={dialogRef} tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby={titleId} className={`modal ${wide ? 'modal-wide' : ''}`}><div className="modal-head"><h2 id={titleId}>{title}</h2><button className="icon-btn" onClick={onClose} aria-label="Fechar"><X size={18}/></button></div>{children}</div></div>
}
export function Field({ label, children, hint }: { label: string; children: ReactNode; hint?: string }) { return <label className="field"><span>{label}</span>{children}{hint && <small>{hint}</small>}</label> }
export function Input({ label, hint, ...props }: InputHTMLAttributes<HTMLInputElement> & { label: string; hint?: string }) { return <Field label={label} hint={hint}><input {...props}/></Field> }
export function Select({ label, children, ...props }: SelectHTMLAttributes<HTMLSelectElement> & { label: string; children: ReactNode }) { return <Field label={label}><select {...props}>{children}</select></Field> }
export function Empty({ title = 'Nada por aqui ainda', text = 'Quando houver informações, elas aparecerão nesta área.' }: { title?: string; text?: string }) { return <div className="empty-state"><div className="empty-icon"><Search size={22}/></div><strong>{title}</strong><span>{text}</span></div> }
export function Loading() { return <div className="loading-state" role="status" aria-live="polite"><LoaderCircle className="spin" size={24}/><span>Carregando informações...</span></div> }
export function ErrorText({ children }: { children: ReactNode }) { return <div className="error-text" role="alert"><AlertCircle size={16}/>{children}</div> }
export function StatusPill({ value }: { value: string }) { const normalized = value.toLowerCase(); const cls = ['active','paid','completed','confirmed','signed'].includes(normalized) ? 'positive' : ['canceled','canceled_by_professional','inactive','overdue','no_show','no_show_notice','suspended'].includes(normalized) ? 'negative' : 'neutral'; const label: Record<string,string> = { active:'Ativo', inactive:'Inativo', scheduled:'Agendado', confirmed:'Presença confirmada', in_progress:'Em andamento', completed:'Concluído', canceled:'Cancelado pela recepção', canceled_by_professional:'Cancelado pelo profissional', no_show:'Não compareceu · sem aviso', no_show_notice:'Avisou que faltará', paid:'Pago', pending:'Pendente', overdue:'Em atraso', signed:'Assinado', draft:'Rascunho', trial:'Período de teste', requested:'Solicitado', suspended:'Suspenso', anonymized:'Anonimizado' }; return <span className={`status-pill ${cls}`}>{label[normalized] || value.replace(/_/g,' ')}</span> }
export function AddButton({ onClick, children = 'Novo cadastro' }: { onClick: () => void; children?: ReactNode }) { return <Button onClick={onClick} icon={<Plus size={16}/>}>{children}</Button> }
