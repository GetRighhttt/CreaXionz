//
//  SavedBrushColorsStore.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import Foundation

/// Stores versioned extended sRGB swatches and retains the old integer key for migration recovery.
struct SavedBrushColorsStore {
    private struct Record: Codable {
        let version: Int
        let colorSpace: String
        let colors: [DrawingColorValue]
    }

    let defaults: UserDefaults
    private let key = "savedBrushColors.extendedSRGB.v1"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    func load() -> [DrawingColorValue] {
        if
            let data = defaults.data(forKey: key),
            let record = try? JSONDecoder().decode(Record.self, from: data),
            record.version == 1,
            record.colorSpace == "extended-srgb",
            record.colors.allSatisfy(\.isValid)
        {
            return record.colors
        }
        let legacy = (defaults.array(forKey: "savedBrushColors") as? [NSNumber] ?? [])
            .map { DrawingColorValue(rgb: $0.uint32Value & 0xFFFFFF) }
        // Do not overwrite an unrecognized or damaged newer record during fallback.
        if defaults.object(forKey: key) == nil { save(legacy) }
        return legacy
    }

    /// Invalid records are rejected as a whole; a failed encoding leaves the previous record intact.
    @discardableResult
    func save(_ colors: [DrawingColorValue]) -> Bool {
        guard
            colors.allSatisfy(\.isValid),
            let data = try? JSONEncoder().encode(Record(version: 1, colorSpace: "extended-srgb", colors: colors))
        else {
            return false
        }
        defaults.set(data, forKey: key)
        return true
    }
}
