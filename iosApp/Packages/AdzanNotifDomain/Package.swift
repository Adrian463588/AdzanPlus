// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "AdzanNotifDomain",
    platforms: [
        .iOS(.v16),
        .macOS(.v13),
    ],
    products: [
        .library(
            name: "AdzanNotifDomain",
            targets: ["AdzanNotifDomain"]
        ),
    ],
    targets: [
        .target(
            name: "AdzanNotifDomain",
            resources: [
                .copy("Resources/star_catalog.json"),
                .copy("Resources/constellation_lines.json"),
            ]
        ),
        .testTarget(
            name: "AdzanNotifDomainTests",
            dependencies: ["AdzanNotifDomain"]
        ),
    ]
)
