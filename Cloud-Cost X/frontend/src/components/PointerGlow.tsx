import { useEffect } from 'react'

export default function PointerGlow() {
  useEffect(() => {
    const root = document.documentElement
    const onMove = (event: PointerEvent) => {
      root.style.setProperty('--pointer-x', `${event.clientX}px`)
      root.style.setProperty('--pointer-y', `${event.clientY}px`)
      root.style.setProperty('--pointer-on', '1')
      if (!(event.target instanceof Element)) return
      const card = event.target.closest('.card, .auth-card') as HTMLElement | null
      if (!card) return
      const rect = card.getBoundingClientRect()
      const x = (event.clientX - rect.left) / rect.width
      const y = (event.clientY - rect.top) / rect.height
      card.style.setProperty('--card-x', `${event.clientX - rect.left}px`)
      card.style.setProperty('--card-y', `${event.clientY - rect.top}px`)
      card.style.setProperty('--rx', `${(-(y - 0.5) * 1.4).toFixed(2)}deg`)
      card.style.setProperty('--ry', `${((x - 0.5) * 1.4).toFixed(2)}deg`)
    }
    const onLeave = () => root.style.setProperty('--pointer-on', '0')
    window.addEventListener('pointermove', onMove, { passive: true })
    document.addEventListener('mouseleave', onLeave)
    return () => {
      window.removeEventListener('pointermove', onMove)
      document.removeEventListener('mouseleave', onLeave)
    }
  }, [])
  return null
}
