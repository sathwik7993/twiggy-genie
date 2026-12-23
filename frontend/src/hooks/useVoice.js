import { useEffect, useRef, useState } from 'react'

const Recognition = window.SpeechRecognition ?? window.webkitSpeechRecognition
const canSpeak = 'speechSynthesis' in window

export function useVoice({ onTranscript, onHeard }) {
  const [listening, setListening] = useState(false)
  const [speakerOn, setSpeakerOn] = useState(false)
  const [lang, setLang] = useState('en-IN')
  const [error, setError] = useState('')
  const recognition = useRef(null)

  useEffect(
    () => () => {
      recognition.current?.abort()
      if (canSpeak) speechSynthesis.cancel()
    },
    [],
  )

  function stopSpeaking() {
    if (canSpeak) speechSynthesis.cancel()
  }

  function toggleMic() {
    if (listening) {
      recognition.current.stop()
      return
    }
    stopSpeaking() // otherwise the mic picks up our own voice
    const session = new Recognition()
    session.lang = lang
    session.interimResults = true
    session.onresult = (event) => {
      onTranscript(Array.from(event.results, (result) => result[0].transcript).join(''))
    }
    session.onerror = (event) => {
      if (event.error === 'not-allowed') setError('Microphone access is blocked for this site.')
      else if (event.error !== 'aborted') setError("Didn't catch that, please try again.")
    }
    session.onend = () => {
      setListening(false)
      onHeard()
    }
    recognition.current = session
    setError('')
    setListening(true)
    session.start()
  }

  function speak(text) {
    if (!speakerOn || !canSpeak) return
    stopSpeaking()
    const utterance = new SpeechSynthesisUtterance(text.replace(/[*#`_]/g, ''))
    utterance.lang = lang
    speechSynthesis.speak(utterance)
  }

  function toggleSpeaker() {
    if (speakerOn) stopSpeaking()
    setSpeakerOn(!speakerOn)
  }

  return {
    canListen: Boolean(Recognition),
    canSpeak,
    listening,
    speakerOn,
    lang,
    error,
    toggleMic,
    toggleSpeaker,
    toggleLang: () => setLang(lang === 'en-IN' ? 'hi-IN' : 'en-IN'),
    speak,
    stopSpeaking,
  }
}
