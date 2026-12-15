//
//  AppleDrawingStrokeMapper.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import DrawingShared
import UIKit

/// Maps shared path commands and full color values into immutable Core Graphics render snapshots.
enum AppleDrawingStrokeMapper {
    static func map(
        _ stroke: DrawingStroke,
        commands: [DrawingPathCommand]
    ) -> CanvasStroke {
        let path = CGMutablePath()
        var firstPoint: CGPoint?
        var extendsFromStart = false

        for command in commands {
            let point = CGPoint(x: CGFloat(command.x), y: CGFloat(command.y))
            switch command.kind {
            case .move:
                firstPoint = point
                path.move(to: point)
            case .quad:
                let control = CGPoint(x: CGFloat(command.controlX), y: CGFloat(command.controlY))
                path.addQuadCurve(to: point, control: control)
                extendsFromStart = true
            case .line:
                path.addLine(to: point)
                extendsFromStart = extendsFromStart || point != firstPoint
            default:
                break
            }
        }

        return CanvasStroke(
            path: path.copy() ?? path,
            dot: extendsFromStart ? nil : firstPoint,
            color: AppleColorService.color(from: AppleColorService.value(from: stroke.color)),
            width: CGFloat(stroke.width),
            isEraser: stroke.isEraser
        )
    }

}
