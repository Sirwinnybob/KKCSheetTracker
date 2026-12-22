import * as THREE from 'three';
import { LineSegments2 } from 'three/addons/lines/LineSegments2.js';
import { LineSegmentsGeometry } from 'three/addons/lines/LineSegmentsGeometry.js';
import { LineMaterial } from 'three/addons/lines/LineMaterial.js';
import { packedArray } from './staticBatches.js';
import { outlineSegments, findHoleCircles } from './outlineSegments.js';
import { HoleDots } from './holeDots.js';

// Ignore coplanar triangle seams and small changes along curved surfaces.
const EDGE_ANGLE = 30;
// Largest hole that turns into a dot from a distance: 10 mm wide (models are in metres)
const MAX_HOLE_RADIUS = 0.005;

function updateLineResolution(renderer) {
    // Use logical pixels so thickness stays consistent on high-DPI displays and exports.
    renderer.getSize(this.material.resolution);
}

export class MeshEdges {
    constructor(scene) {
        this.scene = scene;
        this.enabled = true;
        this.revealed = true;
        this.lines = new Map();
        this.mergedRoots = new Map(); // root -> merged outline, or null while outlines are off
        this.material = new LineMaterial({
            color: 0x333333,
            linewidth: 1.5,
            transparent: true,
            opacity: 0.45,
            depthTest: true,
            depthWrite: false
        });
        const previous = scene.onBeforeRender;
        scene.onBeforeRender = (renderer, renderedScene, camera, ...rest) => {
            previous.call(scene, renderer, renderedScene, camera, ...rest);
            for (const outlines of this.mergedRoots.values()) {
                if (outlines?.visible) outlines.userData.holeDots?.update(renderer, camera);
            }
        };
    }

    setEnabled(enabled) {
        this.enabled = enabled;
        if (enabled) this.add(this.scene);
        this.mergedRoots.forEach((outlines, root) => { if (enabled && !outlines) this.addMerged(root); });
        this._applyVisibility();
    }

    setRevealed(revealed) {
        this.revealed = revealed;
        this._applyVisibility();
    }

    _applyVisibility() {
        const visible = this.enabled && this.revealed;
        this.lines.forEach(line => { line.visible = visible; });
        this.mergedRoots.forEach(outlines => { if (outlines) outlines.visible = visible; });
    }

    // Draw all outlines of a large, static model in one call instead of one per part.
    addMerged(root) {
        this.mergedRoots.set(root, null);
        if (!this.enabled) return;
        root.updateWorldMatrix(true, true);
        const parts = [];
        const holes = [];
        const glass = [];
        let length = 0;
        root.traverse(obj => {
            if (!obj.isMesh || obj.isLineSegments2 || !obj.geometry?.attributes.position) return;
            // Glass blends with what is behind it, so its outlines keep their own place in the drawing order.
            if (obj.material.transparent) { glass.push(obj); return; }
            const { position } = obj.geometry.attributes;
            const outline = outlineSegments(packedArray(position), obj.geometry.index?.array || null, EDGE_ANGLE);
            const { segments } = outline;
            const m = obj.matrixWorld.elements;
            for (let i = 0; i < segments.length; i += 3) {
                const x = segments[i], y = segments[i + 1], z = segments[i + 2];
                segments[i] = m[0] * x + m[4] * y + m[8] * z + m[12];
                segments[i + 1] = m[1] * x + m[5] * y + m[9] * z + m[13];
                segments[i + 2] = m[2] * x + m[6] * y + m[10] * z + m[14];
            }
            const circles = findHoleCircles(outline, MAX_HOLE_RADIUS);
            if (circles) { holes.push({ circles, segments }); return; }
            parts.push(segments);
            length += segments.length;
        });
        const positions = new Float32Array(length);
        let offset = 0;
        for (const part of parts) {
            positions.set(part, offset);
            offset += part.length;
        }
        const line = this._createLine(new LineSegmentsGeometry().setPositions(positions));
        line.renderOrder = -1; // Behind glass: draw before it
        const outlines = new THREE.Group();
        outlines.name = 'merged-mesh-edges';
        outlines.add(line);
        for (const mesh of glass) {
            const edges = new THREE.EdgesGeometry(mesh.geometry, EDGE_ANGLE);
            const glassLine = this._createLine(new LineSegmentsGeometry().fromEdgesGeometry(edges));
            edges.dispose();
            // At exactly the same depth as its glass, and created later, so it is drawn on top of it
            glassLine.matrixAutoUpdate = false;
            glassLine.matrix.copy(mesh.matrixWorld);
            outlines.add(glassLine);
        }
        if (holes.length) {
            const dots = new HoleDots(holes, geometry => this._createLine(geometry));
            outlines.add(dots.group);
            outlines.userData.holeDots = dots;
        }
        outlines.visible = this.revealed;
        this.scene.add(outlines);
        this.mergedRoots.set(root, outlines);
    }

    _createLine(geometry) {
        const line = new LineSegments2(geometry, this.material);
        line.name = 'mesh-edges';
        line.onBeforeRender = updateLineResolution;
        // Surface taps and double-tap pivoting must still hit the mesh.
        line.raycast = () => {};
        return line;
    }

    add(root) {
        if (!this.enabled || !root) return;
        // Collect first: attaching helpers during traversal changes the graph.
        const meshes = [];
        const collect = obj => {
            if (this.mergedRoots.has(obj) || /^(?:static-batches|merged-mesh-edges)$/.test(obj.name)) return;
            if (obj.isMesh && !obj.isLineSegments2 && obj.geometry?.attributes.position && !this.lines.has(obj)) meshes.push(obj);
            obj.children.forEach(collect);
        };
        collect(root);
        meshes.forEach(mesh => {
            const edges = new THREE.EdgesGeometry(mesh.geometry, EDGE_ANGLE);
            const geometry = new LineSegmentsGeometry().fromEdgesGeometry(edges);
            edges.dispose();
            const line = this._createLine(geometry);
            line.visible = this.enabled && this.revealed;
            mesh.add(line);
            this.lines.set(mesh, line);
        });
    }

    remove(root) {
        const meshes = [];
        root.traverse(obj => { if (obj.isMesh && !obj.isLineSegments2) meshes.push(obj); });
        this.removeMeshes(meshes);
        const merged = this.mergedRoots.get(root);
        if (merged) {
            this.scene.remove(merged);
            merged.traverse(line => { if (line.isLineSegments2) line.geometry.dispose(); });
            merged.userData.holeDots?.dispose();
        }
        this.mergedRoots.delete(root);
    }

    removeMeshes(meshes) {
        for (const mesh of meshes) {
            const line = this.lines.get(mesh);
            if (!line) continue;
            mesh.remove(line);
            line.geometry.dispose();
            this.lines.delete(mesh);
        }
    }

    dispose() {
        this.removeMeshes(this.lines.keys());
        for (const root of [...this.mergedRoots.keys()]) this.remove(root);
        this.material.dispose();
    }
}
