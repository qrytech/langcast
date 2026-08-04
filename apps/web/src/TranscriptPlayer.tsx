import { useRef, useState } from 'react'
import type { Transcript } from '@langcast/core'
import { TranscriptView } from './TranscriptView'

interface Props {
  transcript: Transcript
}

export function TranscriptPlayer({ transcript }: Props) {
  const audioRef = useRef<HTMLAudioElement>(null)
  const [currentTime, setCurrentTime] = useState(0)

  function seekTo(start: number) {
    const audio = audioRef.current
    if (!audio) return
    audio.currentTime = start
    void audio.play()
  }

  return (
    <div className="player">
      <audio
        ref={audioRef}
        src={transcript.episode.audio_url}
        controls
        onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
      />
      <TranscriptView segments={transcript.segments} currentTime={currentTime} onSeek={seekTo} />
    </div>
  )
}
