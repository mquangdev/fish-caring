import { Volume2 } from 'lucide-react'
import { useState } from 'react'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Switch } from '@/components/ui/switch'
import { playChime, unlockAudio } from '@/lib/chime'
import { isCompletionSoundOn, setCompletionSound } from '@/lib/soundPreference'

/** Turns the "ting" on completing a task on or off for this device. Turning it on plays it once as a preview. */
export function SoundSettingsCard() {
  const [on, setOn] = useState(isCompletionSoundOn)

  function handleChange(checked: boolean) {
    setOn(checked)
    setCompletionSound(checked)
    if (checked) {
      unlockAudio()
      playChime()
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>Âm thanh</CardTitle>
        <CardDescription>Phát tiếng “ting” khi bạn hoàn thành một việc. Cài đặt này chỉ áp dụng cho thiết bị này.</CardDescription>
      </CardHeader>
      <CardContent>
        <div className="flex items-center justify-between gap-3">
          <label htmlFor="completion-sound" className="flex items-center gap-2 text-sm font-medium">
            <Volume2 className="size-5 text-muted-foreground" aria-hidden="true" />
            Âm thanh khi hoàn thành việc
          </label>
          <Switch id="completion-sound" checked={on} onCheckedChange={handleChange} />
        </div>
      </CardContent>
    </Card>
  )
}
