// Vertices closer than this are the same corner (same precision as THREE.EdgesGeometry)
const PRECISION = 1e4;

/**
 * The visible edges of a mesh: open borders, and creases sharper than `thresholdAngle` degrees.
 *
 * Gives the same segments as THREE.EdgesGeometry, several times faster because it matches
 * corners by number instead of by string. That matters for models with thousands of parts.
 *
 * @param {ArrayLike<number>} positions packed x, y, z values
 * @param {ArrayLike<number> | null} index
 * @returns {{ segments: Float32Array, corners: Int32Array }} six values and two corner ids per segment
 */
export function outlineSegments(positions, index, thresholdAngle) {
    const thresholdDot = Math.cos(Math.PI / 180 * thresholdAngle);
    const vertexCount = positions.length / 3;
    const indexCount = index ? index.length : vertexCount;

    // Give equal corners the same id
    let tableSize = 16;
    while (tableSize < vertexCount * 2) tableSize *= 2;
    const table = new Int32Array(tableSize);
    const rounded = new Float64Array(positions.length);
    const ids = new Int32Array(vertexCount);
    for (let v = 0; v < vertexCount; v++) {
        const o = v * 3;
        const x = rounded[o] = Math.round(positions[o] * PRECISION);
        const y = rounded[o + 1] = Math.round(positions[o + 1] * PRECISION);
        const z = rounded[o + 2] = Math.round(positions[o + 2] * PRECISION);
        let slot = (Math.imul(x | 0, 73856093) ^ Math.imul(y | 0, 19349663) ^ Math.imul(z | 0, 83492791)) & (tableSize - 1);
        for (;;) {
            const other = table[slot] - 1;
            if (other < 0) {
                table[slot] = v + 1;
                ids[v] = v;
                break;
            }
            if (rounded[other * 3] === x && rounded[other * 3 + 1] === y && rounded[other * 3 + 2] === z) {
                ids[v] = other;
                break;
            }
            slot = (slot + 1) & (tableSize - 1);
        }
    }

    const edges = new Map(); // directed edge -> its triangle corner, or -1 once paired
    const normals = new Float64Array(indexCount);
    const starts = [];
    const ends = [];
    const at = i => (index ? index[i] : i);
    for (let i = 0; i + 2 < indexCount; i += 3) {
        const a = at(i), b = at(i + 1), c = at(i + 2);
        if (ids[a] === ids[b] || ids[b] === ids[c] || ids[c] === ids[a]) continue;

        const cbx = positions[c * 3] - positions[b * 3], cby = positions[c * 3 + 1] - positions[b * 3 + 1], cbz = positions[c * 3 + 2] - positions[b * 3 + 2];
        const abx = positions[a * 3] - positions[b * 3], aby = positions[a * 3 + 1] - positions[b * 3 + 1], abz = positions[a * 3 + 2] - positions[b * 3 + 2];
        let nx = cby * abz - cbz * aby, ny = cbz * abx - cbx * abz, nz = cbx * aby - cby * abx;
        const length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 0) { nx /= length; ny /= length; nz /= length; }
        normals[i] = nx; normals[i + 1] = ny; normals[i + 2] = nz;

        for (let k = 0; k < 3; k++) {
            const from = at(i + k), to = at(i + (k + 1) % 3);
            const key = ids[from] * vertexCount + ids[to];
            const reverseKey = ids[to] * vertexCount + ids[from];
            const twin = edges.get(reverseKey);
            if (twin !== undefined && twin >= 0) {
                const t = twin - twin % 3;
                if (nx * normals[t] + ny * normals[t + 1] + nz * normals[t + 2] <= thresholdDot) {
                    starts.push(from);
                    ends.push(to);
                }
                edges.set(reverseKey, -1);
            } else if (!edges.has(key)) {
                edges.set(key, i + k);
            }
        }
    }
    for (const corner of edges.values()) {
        if (corner < 0) continue;
        starts.push(at(corner));
        ends.push(at(corner - corner % 3 + (corner % 3 + 1) % 3));
    }

    const segments = new Float32Array(starts.length * 6);
    const corners = new Int32Array(starts.length * 2);
    for (let s = 0; s < starts.length; s++) {
        for (let k = 0; k < 3; k++) {
            segments[s * 6 + k] = positions[starts[s] * 3 + k];
            segments[s * 6 + 3 + k] = positions[ends[s] * 3 + k];
        }
        corners[s * 2] = ids[starts[s]];
        corners[s * 2 + 1] = ids[ends[s]];
    }
    return { segments, corners };
}

/**
 * Recognise drilled holes. Cabinet Vision draws a hole as separate parts, a flat disc and an open
 * tube, whose outlines are nothing but small circles. Solid round parts such as knobs also have
 * other outlines or are larger, so they do not match.
 *
 * @param {Float32Array} segments outline of one part, in world space
 * @returns {null | Array<{ center: number[], normal: number[], radius: number }>} its circles
 */
export function findHoleCircles({ segments, corners }, maxRadius) {
    const count = corners.length / 2;
    if (count < 8 || count > 96) return null;

    const next = new Map(); // corner -> the segments that touch it
    for (let s = 0; s < count; s++) {
        for (const corner of [corners[s * 2], corners[s * 2 + 1]]) {
            if (!next.has(corner)) next.set(corner, []);
            next.get(corner).push(s);
        }
    }
    for (const touching of next.values()) if (touching.length !== 2) return null;

    const circles = [];
    const visited = new Uint8Array(count);
    for (let first = 0; first < count; first++) {
        if (visited[first]) continue;
        const points = [];
        let segment = first;
        let corner = corners[first * 2];
        while (!visited[segment]) {
            visited[segment] = 1;
            const atStart = corners[segment * 2] === corner;
            const o = segment * 6 + (atStart ? 0 : 3);
            points.push([segments[o], segments[o + 1], segments[o + 2]]);
            corner = corners[segment * 2 + (atStart ? 1 : 0)];
            const [s1, s2] = next.get(corner);
            segment = s1 === segment ? s2 : s1;
        }
        if (points.length < 8) return null;

        const center = [0, 1, 2].map(k => points.reduce((sum, p) => sum + p[k], 0) / points.length);
        const distances = points.map(p => Math.hypot(p[0] - center[0], p[1] - center[1], p[2] - center[2]));
        const radius = distances.reduce((sum, d) => sum + d, 0) / points.length;
        if (radius > maxRadius || distances.some(d => Math.abs(d - radius) > radius * 0.05)) return null;

        const u = points[0].map((value, k) => value - center[k]);
        const w = points[Math.round(points.length / 4)].map((value, k) => value - center[k]);
        const normal = [u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0]];
        const length = Math.hypot(...normal);
        if (!(length > 0)) return null;
        circles.push({ center, normal: normal.map(value => value / length), radius });
    }
    return circles;
}
