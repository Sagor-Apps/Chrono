import {
  addDays,
  addMinutesToTime,
  makeIsoDate,
  pad2,
  pad4,
  parseIsoDate,
} from '../domain/dateUtils';
import {
  RecurrenceEndType,
  RecurrenceFrequency,
  type CalendarEvent,
  type IsoDate,
  type IsoTime,
  type RecurrenceRule,
} from '../domain/models';

const ICS_DOW = ['MO', 'TU', 'WE', 'TH', 'FR', 'SA', 'SU'] as const;

function escapeText(input: string): string {
  return input
    .replace(/\\/g, '\\\\')
    .replace(/\r?\n/g, '\\n')
    .replace(/,/g, '\\,')
    .replace(/;/g, '\\;');
}

function unescapeText(input: string): string {
  return input
    .replace(/\\n/gi, '\n')
    .replace(/\\,/g, ',')
    .replace(/\\;/g, ';')
    .replace(/\\\\/g, '\\');
}

function formatIcsDate(iso: IsoDate): string {
  return iso.replace(/-/g, '');
}

function formatIcsDateTimeUtc(date: IsoDate, time: IsoTime): string {
  const { year, month, day } = parseIsoDate(date);
  const [h, m] = time.split(':').map(Number);
  const dt = new Date(year, month - 1, day, h || 0, m || 0, 0, 0);
  return `${pad4(dt.getUTCFullYear())}${pad2(dt.getUTCMonth() + 1)}${pad2(dt.getUTCDate())}T${pad2(dt.getUTCHours())}${pad2(dt.getUTCMinutes())}${pad2(dt.getUTCSeconds())}Z`;
}

/**
 * 100% offline RFC 5545 iCalendar (.ics) exporter matching IcsConverter.kt.
 */
export function exportEventsToIcs(events: CalendarEvent[]): string {
  const lines: string[] = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Chrono//Offline Calendar//EN',
    'CALSCALE:GREGORIAN',
  ];

  for (const event of events) {
    lines.push('BEGIN:VEVENT');
    lines.push(`UID:chrono-${event.id}@offline`);
    lines.push(`SUMMARY:${escapeText(event.title)}`);
    if (event.description.trim()) {
      lines.push(`DESCRIPTION:${escapeText(event.description)}`);
    }
    if (event.location.trim()) {
      lines.push(`LOCATION:${escapeText(event.location)}`);
    }
    if (event.isAllDay) {
      lines.push(`DTSTART;VALUE=DATE:${formatIcsDate(event.startDate)}`);
      lines.push(`DTEND;VALUE=DATE:${formatIcsDate(addDays(event.endDate, 1))}`);
    } else {
      lines.push(`DTSTART:${formatIcsDateTimeUtc(event.startDate, event.startTime)}`);
      lines.push(`DTEND:${formatIcsDateTimeUtc(event.endDate, event.endTime)}`);
    }

    const rule = event.recurrenceRule;
    if (rule && rule.frequency !== RecurrenceFrequency.NONE) {
      const freq =
        rule.frequency === RecurrenceFrequency.DAILY
          ? 'DAILY'
          : rule.frequency === RecurrenceFrequency.WEEKLY || rule.frequency === RecurrenceFrequency.CUSTOM
            ? 'WEEKLY'
            : rule.frequency === RecurrenceFrequency.MONTHLY
              ? 'MONTHLY'
              : 'YEARLY';
      const parts = [`FREQ=${freq}`, `INTERVAL=${Math.max(1, rule.interval)}`];
      if (
        (rule.frequency === RecurrenceFrequency.WEEKLY || rule.frequency === RecurrenceFrequency.CUSTOM) &&
        rule.daysOfWeek.length > 0
      ) {
        parts.push(`BYDAY=${rule.daysOfWeek.map((d) => ICS_DOW[d - 1]).join(',')}`);
      }
      if (rule.endType === RecurrenceEndType.COUNT && rule.count !== null) {
        parts.push(`COUNT=${rule.count}`);
      }
      lines.push(`RRULE:${parts.join(';')}`);
    }

    lines.push('END:VEVENT');
  }

  lines.push('END:VCALENDAR');
  return lines.join('\r\n') + '\r\n';
}

function parseYyyyMmDd(raw: string): IsoDate | null {
  if (!/^\d{8}/.test(raw)) return null;
  const y = Number(raw.slice(0, 4));
  const m = Number(raw.slice(4, 6));
  const d = Number(raw.slice(6, 8));
  if (m < 1 || m > 12 || d < 1 || d > 31) return null;
  return makeIsoDate(y, m, d);
}

function parseIcsDateTime(value: string): { date: IsoDate; time: IsoTime } | null {
  const clean = value.trim();
  if (/^\d{8}T\d{6}Z$/i.test(clean)) {
    const y = Number(clean.slice(0, 4));
    const mo = Number(clean.slice(4, 6));
    const d = Number(clean.slice(6, 8));
    const h = Number(clean.slice(9, 11));
    const mi = Number(clean.slice(11, 13));
    const s = Number(clean.slice(13, 15));
    const dt = new Date(Date.UTC(y, mo - 1, d, h, mi, s));
    if (Number.isNaN(dt.getTime())) return null;
    return {
      date: makeIsoDate(dt.getFullYear(), dt.getMonth() + 1, dt.getDate()),
      time: `${pad2(dt.getHours())}:${pad2(dt.getMinutes())}`,
    };
  }
  if (/^\d{8}T\d{6}/.test(clean)) {
    const date = parseYyyyMmDd(clean.slice(0, 8));
    if (!date) return null;
    const h = Math.min(23, Math.max(0, Number(clean.slice(9, 11))));
    const mi = Math.min(59, Math.max(0, Number(clean.slice(11, 13))));
    return { date, time: `${pad2(h)}:${pad2(mi)}` };
  }
  const dateOnly = parseYyyyMmDd(clean);
  if (!dateOnly) return null;
  return { date: dateOnly, time: '00:00' };
}

function parseRRule(raw: string): RecurrenceRule | null {
  const map = new Map<string, string>();
  for (const part of raw.split(';')) {
    const idx = part.indexOf('=');
    if (idx > 0) {
      map.set(part.slice(0, idx).trim().toUpperCase(), part.slice(idx + 1).trim().toUpperCase());
    }
  }
  const freqRaw = map.get('FREQ');
  let frequency: RecurrenceFrequency;
  if (freqRaw === 'DAILY') frequency = RecurrenceFrequency.DAILY;
  else if (freqRaw === 'WEEKLY') frequency = RecurrenceFrequency.WEEKLY;
  else if (freqRaw === 'MONTHLY') frequency = RecurrenceFrequency.MONTHLY;
  else if (freqRaw === 'YEARLY') frequency = RecurrenceFrequency.YEARLY;
  else return null;

  const interval = Math.max(1, parseInt(map.get('INTERVAL') ?? '1', 10) || 1);
  const countParsed = map.has('COUNT') ? parseInt(map.get('COUNT') ?? '', 10) : NaN;
  const count = Number.isFinite(countParsed) && countParsed > 0 ? countParsed : null;

  const byDayRaw = map.get('BYDAY');
  const daysOfWeek = byDayRaw
    ? byDayRaw
        .split(',')
        .map((tok) => ICS_DOW.indexOf(tok.slice(-2) as (typeof ICS_DOW)[number]) + 1)
        .filter((n): n is 1 | 2 | 3 | 4 | 5 | 6 | 7 => n >= 1 && n <= 7)
    : [];

  return {
    frequency,
    interval,
    daysOfWeek,
    endType: count !== null ? RecurrenceEndType.COUNT : RecurrenceEndType.NEVER,
    count,
    untilEpochDay: null,
    exceptionEpochDays: [],
  };
}

export function parseEventsFromIcs(
  icsContent: string,
  defaultReminderMinutes = 10
): Omit<CalendarEvent, 'id'>[] {
  const unfolded = icsContent.replace(/\r?\n[ \t]/g, '');
  const lines = unfolded.split(/\r?\n/);
  const parsed: Omit<CalendarEvent, 'id'>[] = [];
  const zoneId = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  const now = Date.now();

  let inEvent = false;
  let summary = '';
  let description = '';
  let location = '';
  let dtStartRaw: string | null = null;
  let dtEndRaw: string | null = null;
  let rruleRaw: string | null = null;

  for (const rawLine of lines) {
    const trimmed = rawLine.trim();
    if (/^BEGIN:VEVENT$/i.test(trimmed)) {
      inEvent = true;
      summary = '';
      description = '';
      location = '';
      dtStartRaw = null;
      dtEndRaw = null;
      rruleRaw = null;
    } else if (/^END:VEVENT$/i.test(trimmed)) {
      if (inEvent && summary.trim() && dtStartRaw) {
        const startVal = dtStartRaw.slice(dtStartRaw.indexOf(':') + 1).trim();
        const isAllDay = dtStartRaw.toUpperCase().includes('VALUE=DATE') && !startVal.includes('T');
        const start = isAllDay
          ? (() => {
              const d = parseYyyyMmDd(startVal);
              return d ? { date: d, time: '00:00' as IsoTime } : null;
            })()
          : parseIcsDateTime(startVal);

        if (start) {
          const endVal = dtEndRaw ? dtEndRaw.slice(dtEndRaw.indexOf(':') + 1).trim() : null;
          let end: { date: IsoDate; time: IsoTime };
          if (isAllDay) {
            const parsedEndDate = endVal ? parseYyyyMmDd(endVal) : null;
            const inclusive = parsedEndDate ? addDays(parsedEndDate, -1) : start.date;
            end = { date: inclusive < start.date ? start.date : inclusive, time: '23:59' };
          } else {
            const parsedEnd = endVal ? parseIcsDateTime(endVal) : null;
            if (parsedEnd) {
              end = parsedEnd;
            } else {
              const plus = addMinutesToTime(start.time, 60);
              end = { date: addDays(start.date, plus.dayOverflow), time: plus.time };
            }
          }

          parsed.push({
            title: summary.trim(),
            description,
            location,
            startDate: start.date,
            startTime: start.time,
            endDate: end.date,
            endTime: end.time,
            isAllDay,
            zoneId,
            categoryId: 1,
            recurrenceRule: rruleRaw ? parseRRule(rruleRaw) : null,
            reminderMinutes: defaultReminderMinutes >= 0 ? [defaultReminderMinutes] : [],
            createdAtMillis: now,
            updatedAtMillis: now,
          });
        }
      }
      inEvent = false;
    } else if (inEvent) {
      const colonIdx = trimmed.indexOf(':');
      if (colonIdx > 0) {
        const keyPart = trimmed.slice(0, colonIdx).toUpperCase();
        const valuePart = trimmed.slice(colonIdx + 1);
        const propName = keyPart.split(';')[0];
        if (propName === 'SUMMARY') summary = unescapeText(valuePart);
        else if (propName === 'DESCRIPTION') description = unescapeText(valuePart);
        else if (propName === 'LOCATION') location = unescapeText(valuePart);
        else if (propName === 'DTSTART') dtStartRaw = trimmed;
        else if (propName === 'DTEND') dtEndRaw = trimmed;
        else if (propName === 'RRULE') rruleRaw = valuePart;
      }
    }
  }

  return parsed;
}
