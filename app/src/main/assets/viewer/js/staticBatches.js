import * as THREE from 'three';

// Small models render fast already, so keep them as plain meshes.
export const MIN_BATCH_MESHES = 64;

// Up to this many changed meshes are drawn on their own instead of rebuilding batches.
// Highlighting and painting single panels stays instant this way.
const MAX_SOLO_CHANGES = 24;

// While the camera moves, look for changed parts at most this often. Comparing thousands of parts
// for every frame would take longer than drawing them.
const MOVING_SYNC_MS = 100;

/** Plain, tightly packed values of an attribute. The LOD files interleave theirs. */
export function packedArray(attribute) {
    if (!attribute.isInterleavedBufferAttribute) return attribute.array;
    const { itemSize, count, offset, data } = attribute;
    const packed = new attribute.array.constructor(count * itemSize);
    for (let i = 0; i < count; i++) {
        const start = i * data.stride + offset;
        for (let k = 0; k < itemSize; k++) packed[i * itemSize + k] = data.array[start + k];
    }
    return packed;
}

function canBatch(mesh) {
    const { geometry, material } = mesh;
    const attributes = geometry?.attributes;
    if (!attributes?.position || !attributes.normal || Array.isArray(material) || material.transparent) return false;
    if (mesh.isSkinnedMesh || mesh.isInstancedMesh || Object.keys(geometry.morphAttributes).length) return false;
    return Object.entries(attributes).every(([name, attribute]) =>
        attribute.array instanceof Float32Array && attribute.itemSize === { position: 3, normal: 3, uv: 2 }[name]);
}

/**
 * Draws the thousands of small parts of a cabinet model as one mesh per material.
 *
 * The original model stays in the scene but is hidden, so three.js does not walk its (often
 * 15,000) nodes for every frame. It remains the source of truth: other code keeps picking its
 * meshes (raycasts ignore visibility) and changing their materials and geometry. sync() runs
 * before rendering and updates what is drawn, so callers never need to know about batching.
 *
 * Parts that cannot be merged, such as glass, or that changed on their own, such as a highlighted
 * door, are drawn by a "proxy" mesh that shares the original's geometry and material.
 */
export class StaticBatches {
    constructor(scene) {
        this.scene = scene;
        this.entries = [];
        this.batches = new Map();
        this.group = new THREE.Group();
        this.group.name = 'static-batches';
        scene.add(this.group);
        this.lastSync = -Infinity;
        this.lastView = new THREE.Matrix4();
        const previous = scene.onBeforeRender;
        scene.onBeforeRender = (renderer, renderedScene, camera, ...rest) => {
            previous.call(scene, renderer, renderedScene, camera, ...rest);
            const moving = !this.lastView.equals(camera.matrixWorld);
            this.lastView.copy(camera.matrixWorld);
            if (!moving || performance.now() - this.lastSync >= MOVING_SYNC_MS) this.sync();
        };
    }

    // Call once the model is in the scene, before adding its outlines: glass is drawn in order of
    // creation, and its outline must follow it. The model's transforms must not change afterwards.
    add(root) {
        const meshes = [];
        root.traverse(obj => { if (obj.isMesh && !obj.isLineSegments2) meshes.push(obj); });
        if (meshes.length < MIN_BATCH_MESHES) return;
        root.updateWorldMatrix(true, true);
        root.visible = false;
        root.matrixWorldAutoUpdate = false;
        // An auto-updating scene marks itself as moved every frame and forces its whole tree to follow
        this.scene.matrixAutoUpdate = false;
        for (const mesh of meshes) {
            this.entries.push({
                mesh, root, batch: null, proxy: null, start: 0, count: 0, batchedGeometry: null,
                geometry: null, material: null, map: null, opacity: 1, visible: true,
                r: 0, g: 0, b: 0, er: 0, eg: 0, eb: 0, emissiveIntensity: 0
            });
        }
        this.sync();
    }

    remove(root) {
        const removed = this.entries.filter(entry => entry.root === root);
        if (!removed.length) return;
        this.entries = this.entries.filter(entry => entry.root !== root);
        for (const entry of removed) this._setProxy(entry, false);
        this._rebuild(new Set(removed.map(entry => entry.batch).filter(Boolean)), []);
        root.visible = true;
        root.matrixWorldAutoUpdate = true;
    }

    sync() {
        this.lastSync = performance.now();
        const changed = [];
        for (const entry of this.entries) {
            const { mesh } = entry;
            const { material, geometry } = mesh;
            const { color, emissive } = material;
            if (entry.material === material && entry.geometry === geometry && entry.visible === mesh.visible
                && entry.map === material.map && entry.opacity === material.opacity
                && (!color || (entry.r === color.r && entry.g === color.g && entry.b === color.b))
                && (!emissive || (entry.er === emissive.r && entry.eg === emissive.g && entry.eb === emissive.b
                    && entry.emissiveIntensity === material.emissiveIntensity))) continue;
            entry.material = material;
            entry.geometry = geometry;
            entry.visible = mesh.visible;
            entry.map = material.map;
            entry.opacity = material.opacity;
            if (color) { entry.r = color.r; entry.g = color.g; entry.b = color.b; }
            if (emissive) {
                entry.er = emissive.r; entry.eg = emissive.g; entry.eb = emissive.b;
                entry.emissiveIntensity = material.emissiveIntensity;
            }
            changed.push(entry);
        }
        if (!changed.length) return;

        if (changed.length <= MAX_SOLO_CHANGES) {
            for (const entry of changed) this._setProxy(entry, !this._matchesBatch(entry));
            return;
        }
        this._rebuild(new Set(changed.map(entry => entry.batch).filter(Boolean)), changed);
    }

    dispose() {
        for (const root of new Set(this.entries.map(entry => entry.root))) this.remove(root);
        this.scene.remove(this.group);
    }

    _key(entry) {
        const lit = entry.emissiveIntensity && (entry.er || entry.eg || entry.eb);
        return [entry.map ? entry.map.uuid : '', entry.r, entry.g, entry.b,
            lit ? [entry.er, entry.eg, entry.eb, entry.emissiveIntensity] : '',
            entry.material.side, entry.material.type, entry.geometry.attributes.uv ? 1 : 0].join('|');
    }

    _matchesBatch(entry) {
        return !!entry.batch && entry.visible && canBatch(entry.mesh)
            && entry.geometry === entry.batchedGeometry && this._key(entry) === entry.batch.key;
    }

    // Switch one part between being drawn by its batch and by its own proxy
    _setProxy(entry, wanted) {
        if (wanted && entry.proxy) {
            entry.proxy.geometry = entry.geometry;
            entry.proxy.material = entry.material;
            entry.proxy.visible = entry.visible;
            return;
        }
        if (wanted === !!entry.proxy) return;
        if (wanted) {
            const proxy = new THREE.Mesh(entry.geometry, entry.material);
            proxy.name = 'static-batch-proxy';
            proxy.visible = entry.visible;
            proxy.matrixAutoUpdate = false;
            proxy.matrix.copy(entry.mesh.matrixWorld);
            proxy.updateMatrixWorld(true);
            proxy.raycast = () => {}; // Taps must hit the original parts
            this.group.add(proxy);
            entry.proxy = proxy;
        } else {
            this.group.remove(entry.proxy);
            entry.proxy = null;
        }
        if (!entry.batch) return;
        const index = entry.batch.mesh.geometry.index;
        if (wanted) index.array.fill(0, entry.start, entry.start + entry.count);
        else index.array.set(entry.batch.indices.subarray(entry.start, entry.start + entry.count), entry.start);
        index.needsUpdate = true;
    }

    // Rebuild the affected batches, plus any batch the changed parts now belong to
    _rebuild(affected, changed) {
        const pending = new Set(changed);
        const isMergeable = entry => entry.visible && canBatch(entry.mesh);
        for (const entry of this.entries) if (affected.has(entry.batch)) pending.add(entry);
        for (const entry of pending) {
            const batch = isMergeable(entry) && this.batches.get(this._key(entry));
            if (batch) affected.add(batch);
        }
        for (const entry of this.entries) if (affected.has(entry.batch)) pending.add(entry);
        for (const batch of affected) {
            this.batches.delete(batch.key);
            this._disposeBatch(batch);
        }

        const groups = new Map();
        // this.entries keeps the original drawing order within each batch
        for (const entry of this.entries) {
            if (!pending.has(entry)) continue;
            entry.batch = null;
            const mergeable = isMergeable(entry);
            this._setProxy(entry, !mergeable);
            if (!mergeable) continue;
            const key = this._key(entry);
            if (!groups.has(key)) groups.set(key, []);
            groups.get(key).push(entry);
        }
        for (const [key, entries] of groups) this._build(key, entries);
    }

    _build(key, entries) {
        let vertexCount = 0;
        let indexCount = 0;
        for (const { geometry } of entries) {
            vertexCount += geometry.attributes.position.count;
            indexCount += (geometry.index || geometry.attributes.position).count;
        }
        const positions = new Float32Array(vertexCount * 3);
        const normals = new Float32Array(vertexCount * 3);
        const uvs = entries[0].geometry.attributes.uv ? new Float32Array(vertexCount * 2) : null;
        const indices = new Uint32Array(indexCount);
        const batch = { key, indices, mesh: null };
        const normalMatrix = new THREE.Matrix3();
        let vertexOffset = 0;
        let indexOffset = 0;

        for (const entry of entries) {
            const { geometry, mesh } = entry;
            const position = packedArray(geometry.attributes.position);
            const normal = packedArray(geometry.attributes.normal);
            const m = mesh.matrixWorld.elements;
            const n = normalMatrix.getNormalMatrix(mesh.matrixWorld).elements;
            for (let i = 0; i < position.length; i += 3) {
                const x = position[i], y = position[i + 1], z = position[i + 2];
                const nx = normal[i], ny = normal[i + 1], nz = normal[i + 2];
                const o = vertexOffset * 3 + i;
                positions[o] = m[0] * x + m[4] * y + m[8] * z + m[12];
                positions[o + 1] = m[1] * x + m[5] * y + m[9] * z + m[13];
                positions[o + 2] = m[2] * x + m[6] * y + m[10] * z + m[14];
                const tx = n[0] * nx + n[3] * ny + n[6] * nz;
                const ty = n[1] * nx + n[4] * ny + n[7] * nz;
                const tz = n[2] * nx + n[5] * ny + n[8] * nz;
                const length = Math.sqrt(tx * tx + ty * ty + tz * tz) || 1;
                normals[o] = tx / length;
                normals[o + 1] = ty / length;
                normals[o + 2] = tz / length;
            }
            if (uvs) uvs.set(packedArray(geometry.attributes.uv), vertexOffset * 2);

            const count = (geometry.index || geometry.attributes.position).count;
            // Mirrored parts need reversed winding to keep their lit side
            const mirrored = mesh.matrixWorld.determinant() < 0;
            for (let i = 0; i < count; i++) {
                const corner = mirrored ? i - (i % 3) + (2 - i % 3) : i;
                indices[indexOffset + i] = vertexOffset + (geometry.index ? geometry.index.array[corner] : corner);
            }
            entry.batch = batch;
            entry.batchedGeometry = geometry;
            entry.start = indexOffset;
            entry.count = count;
            vertexOffset += geometry.attributes.position.count;
            indexOffset += count;
        }

        const geometry = new THREE.BufferGeometry();
        geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3));
        geometry.setAttribute('normal', new THREE.BufferAttribute(normals, 3));
        if (uvs) geometry.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
        geometry.setIndex(new THREE.BufferAttribute(indices.slice(), 1));

        batch.mesh = new THREE.Mesh(geometry, entries[0].material.clone());
        batch.mesh.name = 'static-batch';
        batch.mesh.matrixAutoUpdate = false;
        batch.mesh.raycast = () => {};
        this.group.add(batch.mesh);
        this.batches.set(key, batch);
    }

    _disposeBatch(batch) {
        this.group.remove(batch.mesh);
        batch.mesh.geometry.dispose();
        batch.mesh.material.dispose();
    }
}
