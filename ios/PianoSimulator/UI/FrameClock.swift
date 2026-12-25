import QuartzCore

/** Calls `onFrame` with a millisecond clock on every screen refresh while running. */
final class FrameClock {
    private var link: CADisplayLink?
    private let onFrame: (Double) -> Void

    init(onFrame: @escaping (Double) -> Void) {
        self.onFrame = onFrame
    }

    func start() {
        guard link == nil else { return }

        let link = CADisplayLink(target: self, selector: #selector(step))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    func stop() {
        link?.invalidate()
        link = nil
    }

    @objc private func step(_ link: CADisplayLink) {
        onFrame(link.timestamp * 1000)
    }
}
