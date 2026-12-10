import { test, expect } from '@playwright/test'
import { loginAs } from './helpers'

const OWNER = 'proprietaria@cliniccare.demo'
const PASSWORD = 'ClinicCare@2026'

test('API integrada rejeita conclusão antecipada e conflito de horário', async ({ page }) => {
  await loginAs(page, OWNER, PASSWORD)
  await expect(page).toHaveURL(/\/app/)

  const accessToken = await page.evaluate(() => localStorage.getItem('cliniccare.access'))
  expect(accessToken).toBeTruthy()
  const headers = { Authorization: `Bearer ${accessToken}` }

  const patientsResponse = await page.request.get('/api/patients?status=ACTIVE', { headers })
  expect(patientsResponse.ok()).toBeTruthy()
  const patients = await patientsResponse.json() as Array<{ id: string }>
  expect(patients.length).toBeGreaterThan(0)

  const resourcesResponse = await page.request.get('/api/appointments/resources', { headers })
  expect(resourcesResponse.ok()).toBeTruthy()
  const resources = await resourcesResponse.json() as { therapists: Array<{ id: string }> }
  expect(resources.therapists.length).toBeGreaterThan(0)

  const startsAt = new Date(Date.now() + 420 * 24 * 60 * 60 * 1000)
  startsAt.setUTCHours(15, 17, 0, 0)
  const endsAt = new Date(startsAt.getTime() + 50 * 60 * 1000)
  const payload = {
    patientId: patients[0].id,
    therapistId: resources.therapists[0].id,
    title: 'E2E - política de agendamento',
    startsAt: startsAt.toISOString(),
    endsAt: endsAt.toISOString(),
    status: 'SCHEDULED',
  }

  const createdResponse = await page.request.post('/api/appointments', { headers, data: payload })
  expect(createdResponse.ok()).toBeTruthy()
  const created = await createdResponse.json() as Array<{ id: string; status: string }>
  expect(created).toHaveLength(1)
  const appointmentId = created[0].id

  try {
    expect(created[0].status).toBe('SCHEDULED')

    const prematureCompletion = await page.request.patch(`/api/appointments/${appointmentId}/status`, {
      headers,
      data: { status: 'COMPLETED' },
    })
    expect(prematureCompletion.status()).toBe(400)

    const overlapping = await page.request.post('/api/appointments', { headers, data: payload })
    expect(overlapping.status()).toBe(400)

    const stillScheduled = await page.request.get(`/api/appointments/${appointmentId}`, { headers })
    expect(stillScheduled.ok()).toBeTruthy()
    const appointment = await stillScheduled.json() as { status: string }
    expect(appointment.status).toBe('SCHEDULED')
  } finally {
    await page.request.delete(`/api/appointments/${appointmentId}`, { headers })
  }
})
