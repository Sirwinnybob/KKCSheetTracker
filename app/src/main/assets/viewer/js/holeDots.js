import * as THREE from 'three';
import { LineSegmentsGeometry } from 'three/addons/lines/LineSegmentsGeometry.js';

// Holes at least this wide on screen (in CSS pixels) show their real outline; smaller ones are dots.
const DETAIL_PIXELS = 12;
const DOT_CORNERS = 8;
// Lift dots off the panel so the panel does not cover them
const DOT_OFFSET = 0.0004;

/**
 * Drilled holes: flat black dots from a distance, their real outlines up close.
 * A kitchen has thousands of shelf-pin holes whose outlines are over a third of all outlines,
 * yet from a distance each one is only a few pixels.
 */
export class HoleDots {
    /** @param {Array<{ circles: object[], segments: Float32Array }>} holes one entry per hole part, in world space */
    constructor(holes, createLine) {
        this.group = new THREE.Group();
        this.group.name = 'hole-dots';
        this.holes = holes;
        this.near = new Uint8Array(holes.length);
        this.size = new THREE.Vector2();

        const circles = [];
        this.ranges = holes.map(hole => {
            const start = circles.length;
            circles.push(...hole.circles);
            return [start, circles.length];
        });
        this._createDots(circles);

        const total = holes.reduce((sum, hole) => sum + hole.segments.length, 0);
        this.outlineGeometry = new LineSegmentsGeometry().setPositions(new Float32Array(total));
        this.outlineGeometry.instanceCount = 0;
        this.outlines = createLine(this.outlineGeometry);
        this.outlines.renderOrder = -1;
        this.outlines.frustumCulled = false; // Its contents follow the camera
        this.group.add(this.outlines);
    }

    _createDots(circles) {
        const cornersPerSide = DOT_CORNERS;
        const positions = new Float32Array(circles.length * 2 * cornersPerSide * 3);
        this.indicesPerCircle = 2 * (cornersPerSide - 2) * 3;
        this.indices = new Uint32Array(circles.length * this.indicesPerCircle);
        const normal = new THREE.Vector3(), u = new THREE.Vector3(), w = new THREE.Vector3(), point = new THREE.Vector3();
        let p = 0, i = 0;
        for (const circle of circles) {
            normal.fromArray(circle.normal);
            u.set(Math.abs(normal.x) < 0.9 ? 1 : 0, Math.abs(normal.x) < 0.9 ? 0 : 1, 0).cross(normal).normalize();
            w.crossVectors(normal, u);
            // The panel can be on either side, so put one dot on each; only the outer one is visible
            for (const side of [1, -1]) {
                const first = p / 3;
                for (let c = 0; c < cornersPerSide; c++) {
                    const angle = side * c / cornersPerSide * Math.PI * 2;
                    point.fromArray(circle.center)
                        .addScaledVector(u, Math.cos(angle) * circle.radius)
                        .addScaledVector(w, Math.sin(angle) * circle.radius)
                        .addScaledVector(normal, side * DOT_OFFSET)
                        .toArray(positions, p);
                    p += 3;
                }
                for (let c = 1; c < cornersPerSide - 1; c++) {
                    this.indices[i++] = first;
                    this.indices[i++] = first + c;
                    this.indices[i++] = first + c + 1;
                }
            }
        }
        const geometry = new THREE.BufferGeometry();
        geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3));
        geometry.setIndex(new THREE.BufferAttribute(this.indices.slice(), 1));
        this.dots = new THREE.Mesh(geometry, new THREE.MeshBasicMaterial({ color: 0x000000 }));
        this.dots.name = 'static-hole-dots';
        this.dots.raycast = () => {}; // Taps must hit the surface
        this.group.add(this.dots);
    }

    // Run before each render: swap only the holes that crossed the size limit
    update(renderer, camera) {
        if (!this.group.visible) return;
        renderer.getSize(this.size);
        // CSS pixels covered by one metre at one metre distance
        const scale = this.size.y * camera.projectionMatrix.elements[5] / 2;
        const { x, y, z } = camera.position;
        let changed = false;
        for (let h = 0; h < this.holes.length; h++) {
            const { center, radius } = this.holes[h].circles[0];
            const dx = center[0] - x, dy = center[1] - y, dz = center[2] - z;
            const reach = 2 * radius * scale / DETAIL_PIXELS;
            const near = dx * dx + dy * dy + dz * dz < reach * reach ? 1 : 0;
            if (near === this.near[h]) continue;
            this.near[h] = near;
            changed = true;
            const start = this.ranges[h][0] * this.indicesPerCircle;
            const end = this.ranges[h][1] * this.indicesPerCircle;
            const index = this.dots.geometry.index;
            if (near) index.array.fill(0, start, end);
            else index.array.set(this.indices.subarray(start, end), start);
            index.needsUpdate = true;
        }
        if (!changed) return;

        const buffer = this.outlineGeometry.attributes.instanceStart.data;
        let length = 0;
        for (let h = 0; h < this.holes.length; h++) {
            if (!this.near[h]) continue;
            buffer.array.set(this.holes[h].segments, length);
            length += this.holes[h].segments.length;
        }
        this.outlineGeometry.instanceCount = length / 6;
        if (length) {
            buffer.clearUpdateRanges();
            buffer.addUpdateRange(0, length);
            buffer.needsUpdate = true;
        }
    }

    dispose() {
        this.dots.geometry.dispose();
        this.dots.material.dispose();
        this.outlineGeometry.dispose();
    }
}
