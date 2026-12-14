import { describe, expect, it } from 'vitest'
import { TASK_STYLES, tankTone } from './taskStyle'

describe('taskStyle', () => {
  it('has an icon and colors for every kind of task', () => {
    for (const type of ['FEED', 'WATER_CHANGE', 'FERTILIZE', 'OTHER'] as const) {
      expect(TASK_STYLES[type].icon).toBeTruthy()
      expect(TASK_STYLES[type].tile).toMatch(/^bg-\w+-soft text-\w+$/)
    }
  })

  it('gives each tank a stable color that cycles', () => {
    expect(tankTone(1)).toBe(tankTone(1))
    expect(tankTone(1)).not.toBe(tankTone(2))
    expect(tankTone(1)).toBe(tankTone(5))
  })
})
