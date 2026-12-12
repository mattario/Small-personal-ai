import './style.css'
import { renderApp } from './ui/app'

renderApp(document.querySelector<HTMLDivElement>('#app')!)

if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js'))
}
