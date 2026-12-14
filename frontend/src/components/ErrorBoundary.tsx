import { Component, ReactNode } from 'react'

type Props = { children: ReactNode }
type State = { failed: boolean }
export default class ErrorBoundary extends Component<Props, State> {
  state: State = { failed: false }
  static getDerivedStateFromError(): State { return { failed: true } }
  componentDidCatch(error: unknown) { console.error('Erro de renderização', error) }
  render() {
    if (!this.state.failed) return this.props.children
    return <div className="auth-loading" role="alert">
      <p>Algo deu errado ao exibir esta tela.</p>
      <button type="button" className="btn btn-primary" onClick={() => window.location.reload()}>Recarregar a página</button>
    </div>
  }
}
