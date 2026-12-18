import { localDateTimeToMillis } from '../domain/dateUtils';
import type { EventOccurrence, IsoDate } from '../domain/models';

export interface OfflineHolidayEntry {
  date: IsoDate;
  title: string;
  description: string;
}

export const OFFLINE_HOLIDAYS: OfflineHolidayEntry[] = [
  { date: '2025-01-01', title: "New Year's Day", description: 'Global New Year holiday' },
  { date: '2025-02-21', title: 'International Mother Language Day', description: 'UNESCO observance' },
  { date: '2025-03-08', title: "International Women's Day", description: 'Global observance' },
  { date: '2025-04-22', title: 'Earth Day', description: 'Environmental protection day' },
  { date: '2025-05-01', title: "International Workers' Day", description: 'Labor Day observance' },
  { date: '2025-06-05', title: 'World Environment Day', description: 'UN environment awareness day' },
  { date: '2025-09-21', title: 'International Day of Peace', description: 'UN observance' },
  { date: '2025-10-24', title: 'United Nations Day', description: 'UN anniversary' },
  { date: '2025-12-25', title: 'Christmas Day', description: 'Public holiday' },
  { date: '2026-01-01', title: "New Year's Day", description: 'Global New Year holiday' },
  { date: '2026-01-19', title: 'Martin Luther King Jr. Day', description: 'Federal holiday' },
  { date: '2026-02-21', title: 'International Mother Language Day', description: 'UNESCO observance' },
  { date: '2026-03-08', title: "International Women's Day", description: 'Global observance' },
  { date: '2026-04-22', title: 'Earth Day', description: 'Environmental protection day' },
  { date: '2026-05-01', title: "International Workers' Day", description: 'Labor Day observance' },
  { date: '2026-05-25', title: 'Memorial Day', description: 'Public holiday' },
  { date: '2026-06-05', title: 'World Environment Day', description: 'UN environment awareness day' },
  { date: '2026-06-19', title: 'Juneteenth', description: 'National Independence Day' },
  { date: '2026-07-04', title: 'Independence Day', description: 'Public holiday' },
  { date: '2026-09-07', title: 'Labor Day', description: 'Public holiday' },
  { date: '2026-09-21', title: 'International Day of Peace', description: 'UN observance' },
  { date: '2026-10-24', title: 'United Nations Day', description: 'UN anniversary' },
  { date: '2026-11-11', title: 'Veterans Day', description: 'Public holiday' },
  { date: '2026-11-26', title: 'Thanksgiving Day', description: 'Public holiday' },
  { date: '2026-12-21', title: 'Winter Solstice', description: 'Astronomical winter begins' },
  { date: '2026-12-25', title: 'Christmas Day', description: 'Public holiday' },
  { date: '2026-12-31', title: "New Year's Eve", description: 'Final day of the year' },
  { date: '2027-01-01', title: "New Year's Day", description: 'Global New Year holiday' },
  { date: '2027-02-21', title: 'International Mother Language Day', description: 'UNESCO observance' },
  { date: '2027-03-08', title: "International Women's Day", description: 'Global observance' },
  { date: '2027-04-22', title: 'Earth Day', description: 'Environmental protection day' },
  { date: '2027-05-01', title: "International Workers' Day", description: 'Labor Day observance' },
  { date: '2027-06-05', title: 'World Environment Day', description: 'UN environment awareness day' },
  { date: '2027-07-04', title: 'Independence Day', description: 'Public holiday' },
  { date: '2027-09-21', title: 'International Day of Peace', description: 'UN observance' },
  { date: '2027-10-24', title: 'United Nations Day', description: 'UN anniversary' },
  { date: '2027-11-25', title: 'Thanksgiving Day', description: 'Public holiday' },
  { date: '2027-12-25', title: 'Christmas Day', description: 'Public holiday' },
  { date: '2028-01-01', title: "New Year's Day", description: 'Global New Year holiday' },
];

export function getHolidaysInRange(
  startDate: IsoDate,
  endDate: IsoDate,
  holidayColorArgb = 0xffff6b4a
): EventOccurrence[] {
  const result: EventOccurrence[] = [];
  OFFLINE_HOLIDAYS.forEach((h, idx) => {
    if (h.date >= startDate && h.date <= endDate) {
      result.push({
        eventId: -(idx + 1),
        title: h.title,
        description: h.description,
        location: '',
        occurrenceDate: h.date,
        startDate: h.date,
        startTime: '00:00',
        endDate: h.date,
        endTime: '23:59',
        startMillis: localDateTimeToMillis(h.date, '00:00'),
        endMillis: localDateTimeToMillis(h.date, '23:59') + 59_000,
        isAllDay: true,
        categoryId: 4,
        categoryName: 'Holiday',
        categoryColorArgb: holidayColorArgb,
        isRecurring: false,
        isHoliday: true,
        reminderMinutes: [],
      });
    }
  });
  return result;
}
