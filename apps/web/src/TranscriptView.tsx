import { useEffect, useRef, useState } from 'react'
import type { Segment, Token } from '@langcast/core'

const NO_SPACE_BEFORE = /^[.,!?;:)\]»""'’]/

interface Props {
  segments: Segment[]
  currentTime: number
  /** Omit to render a read-only transcript (e.g. driven by external Spotify sync). */
  onSeek?: (start: number) => void
}

export function TranscriptView({ segments, currentTime, onSeek }: Props) {
  const segmentRefs = useRef<(HTMLDivElement | null)[]>([])
  const [selectedToken, setSelectedToken] = useState<Token | null>(null)

  const activeIndex = segments.findIndex((seg) => currentTime >= seg.start && currentTime < seg.end)

  useEffect(() => {
    if (activeIndex < 0) return
    segmentRefs.current[activeIndex]?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }, [activeIndex])

  return (
    <>
      <div className="transcript">
        {segments.map((seg, i) => (
          <div
            key={i}
            ref={(el) => {
              segmentRefs.current[i] = el
            }}
            className={`segment${i === activeIndex ? ' segment--active' : ''}`}
            onClick={() => onSeek?.(seg.start)}
          >
            <p className="segment__source">
              {seg.tokens.length > 0
                ? seg.tokens.map((token, ti) => (
                    <span key={ti}>
                      {ti > 0 && !NO_SPACE_BEFORE.test(token.surface) ? ' ' : ''}
                      <span
                        className="token"
                        onClick={(e) => {
                          e.stopPropagation()
                          setSelectedToken(token)
                        }}
                      >
                        {token.surface}
                      </span>
                    </span>
                  ))
                : seg.source_text}
            </p>
            <p className="segment__translation">{seg.translated_text}</p>
          </div>
        ))}
      </div>

      {selectedToken && (
        <div className="token-popover-backdrop" onClick={() => setSelectedToken(null)}>
          <div className="token-popover" onClick={(e) => e.stopPropagation()}>
            <button className="token-popover__close" onClick={() => setSelectedToken(null)}>
              ×
            </button>
            <h3>{selectedToken.surface}</h3>
            <dl>
              <dt>lemma</dt>
              <dd>{selectedToken.lemma}</dd>
              <dt>POS</dt>
              <dd>{selectedToken.upos}</dd>
              {Object.entries(selectedToken.feats).map(([key, value]) => (
                <div key={key} className="token-popover__feat">
                  <dt>{key}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
          </div>
        </div>
      )}
    </>
  )
}
