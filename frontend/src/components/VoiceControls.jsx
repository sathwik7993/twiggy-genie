import { MicIcon, SpeakerIcon } from './Icons'

export default function VoiceControls({ voice }) {
  if (!voice.canListen && !voice.canSpeak) return null

  return (
    <div className="voice" role="group" aria-label="Voice">
      {voice.canListen && (
        <button type="button" aria-pressed={voice.listening} onClick={voice.toggleMic}>
          <MicIcon />
          {voice.listening ? 'Listening…' : 'Speak'}
        </button>
      )}
      <button
        type="button"
        onClick={voice.toggleLang}
        aria-label={`Voice language ${voice.lang}. Switch language`}
      >
        {voice.lang === 'en-IN' ? 'English' : 'हिन्दी'}
      </button>
      {voice.canSpeak && (
        <button type="button" aria-pressed={voice.speakerOn} onClick={voice.toggleSpeaker}>
          <SpeakerIcon muted={!voice.speakerOn} />
          Read aloud
        </button>
      )}
    </div>
  )
}
