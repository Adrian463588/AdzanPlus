import Foundation

public enum HijriCalendar {
    public static let firstYear = 1356
    public static let lastYear = 1500
    private static let millisPerDay: Int64 = 86_400_000
    private static let unixEpochJulianDay = 2_440_587.5

    private static let yearStartEpochDays: [Int] = [
        -11981, -11626, -11272, -10918, -10564, -10210, -9855, -9501, -9146, -8792,
        -8438, -8084, -7729, -7375, -7020, -6665, -6311, -5957, -5603, -5249,
        -4894, -4539, -4185, -3830, -3476, -3122, -2768, -2414, -2059, -1704,
        -1350, -996, -642, -288, 67, 422, 776, 1131, 1485, 1839,
        2193, 2547, 2902, 3256, 3611, 3965, 4319, 4673, 5028, 5382,
        5737, 6092, 6446, 6800, 7154, 7508, 7863, 8218, 8572, 8927,
        9281, 9635, 9989, 10344, 10698, 11053, 11407, 11761, 12115, 12469,
        12824, 13179, 13533, 13888, 14242, 14596, 14950, 15304, 15659, 16013,
        16368, 16722, 17076, 17430, 17785, 18139, 18494, 18848, 19203, 19557,
        19911, 20265, 20620, 20975, 21329, 21683, 22038, 22392, 22746, 23101,
        23456, 23810, 24165, 24519, 24873, 25227, 25581, 25936, 26291, 26645,
        26999, 27353, 27708, 28062, 28417, 28771, 29126, 29480, 29834, 30188,
        30542, 30897, 31252, 31606, 31960, 32314, 32668, 33023, 33378, 33732,
        34087, 34441, 34795, 35149, 35504, 35858, 36213, 36567, 36922, 37276,
        37630, 37984, 38339, 38693, 39048,
    ]

    private static let thirtyDayMonthMasks: [Int] = [
        3754, 3732, 3370, 3158, 1198, 2669, 1386, 3413, 3402, 2707,
        1323, 2651, 1338, 1717, 3753, 3410, 3369, 2645, 1197, 1389,
        2794, 1764, 3793, 3490, 2730, 2394, 730, 1465, 2994, 1892,
        1737, 1365, 683, 1243, 2746, 1460, 3497, 3410, 2725, 2349,
        621, 2285, 730, 2773, 2725, 2635, 1175, 2359, 694, 2421,
        3433, 3410, 3221, 2347, 603, 1243, 2517, 1490, 3493, 3402,
        2709, 1357, 2733, 938, 3026, 3012, 2953, 2709, 1325, 1453,
        2922, 1748, 3529, 3474, 2726, 2390, 686, 1389, 874, 2901,
        2730, 2381, 1181, 2397, 698, 1461, 1450, 3413, 2714, 2350,
        622, 1373, 2778, 1748, 1701, 2855, 2637, 1197, 1389, 2906,
        1876, 3913, 3730, 3366, 2646, 854, 1717, 2986, 2962, 2853,
        1675, 2715, 1370, 2778, 1460, 3497, 2898, 2714, 1334, 630,
        1397, 2802, 1748, 1705, 1365, 685, 1213, 2490, 1396, 2921,
        2898, 2709, 1325, 2653, 1242, 2777, 1714, 3733, 3626, 3222,
        2350, 2733, 1386, 3429, 3402,
    ]

    public static func toHijri(
        gregorianEpochMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> HijriDate {
        let localDate = DateComponentsInput.from(
            date: Date(timeIntervalSince1970: Double(gregorianEpochMillis) / 1000.0),
            in: timeZone
        )
        let epochDay = gregorianToEpochDay(localDate)
        guard let yearIndex = yearIndexFor(epochDay: epochDay) else {
            return HijriDate(year: 0, month: 0, day: 0, monthName: "")
        }
        let dayOfYear = epochDay - yearStartEpochDays[yearIndex]
        guard dayOfYear >= 0 && dayOfYear < yearLength(yearIndex: yearIndex) else {
            return HijriDate(year: 0, month: 0, day: 0, monthName: "")
        }

        var remaining = dayOfYear
        var month = 1
        while month <= 12 {
            let len = monthLength(yearIndex: yearIndex, month: month)
            if remaining < len { break }
            remaining -= len
            month += 1
        }

        return HijriDate(
            year: firstYear + yearIndex,
            month: month,
            day: remaining + 1,
            monthName: HijriDate.monthNames[month - 1]
        )
    }

    public static func fromHijri(year: Int, month: Int, day: Int) -> Int64? {
        guard (firstYear...lastYear).contains(year), (1...12).contains(month) else { return nil }
        let yearIndex = year - firstYear
        guard (1...monthLength(yearIndex: yearIndex, month: month)).contains(day) else { return nil }

        var epochDay = yearStartEpochDays[yearIndex]
        for monthIndex in 1..<month {
            epochDay += monthLength(yearIndex: yearIndex, month: monthIndex)
        }
        epochDay += day - 1
        return Int64(epochDay) * millisPerDay
    }

    private static func yearIndexFor(epochDay: Int) -> Int? {
        guard let first = yearStartEpochDays.first, epochDay >= first else { return nil }
        var index = yearStartEpochDays.count - 1
        while index > 0 && epochDay < yearStartEpochDays[index] {
            index -= 1
        }
        return index
    }

    private static func monthLength(yearIndex: Int, month: Int) -> Int {
        (thirtyDayMonthMasks[yearIndex] & (1 << (month - 1))) != 0 ? 30 : 29
    }

    private static func yearLength(yearIndex: Int) -> Int {
        (1...12).reduce(0) { $0 + monthLength(yearIndex: yearIndex, month: $1) }
    }

    private static func gregorianToEpochDay(_ date: DateComponentsInput) -> Int {
        Int(floor(gregorianToJulianDay(date) - unixEpochJulianDay))
    }

    private static func gregorianToJulianDay(_ date: DateComponentsInput) -> Double {
        var y = date.year
        var m = date.month
        if m <= 2 {
            y -= 1
            m += 12
        }
        let century = floor(Double(y) / 100.0)
        return floor(365.25 * Double(y + 4716))
            + floor(30.6001 * Double(m + 1))
            + Double(date.day)
            + 2.0 - century + floor(century / 4.0) - 1524.5
    }
}
