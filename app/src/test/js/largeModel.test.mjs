import { test } from 'node:test';
import assert from 'node:assert/strict';
import { registerHooks } from 'node:module';

const assets = new URL('../../main/assets/viewer/js/', import.meta.url);
registerHooks({ resolve(specifier, context, next) {
    if (specifier === 'three') return { url: new URL('three.module.js', assets).href, shortCircuit: true };
    if (specifier.startsWith('three/addons/')) return { url: new URL(specifier.replace('three/addons/', 'three-addons/'), assets).href, shortCircuit: true };
    return next(specifier, context);
} });
const THREE = await import(new URL('three.module.js', assets));
const { MeshEdges } = await import(new URL('meshEdges.js', assets));
const { StaticBatches } = await import(new URL('staticBatches.js', assets));
const { outlineSegments, findHoleCircles } = await import(new URL('outlineSegments.js', assets));

const renderer = { getSize: size => size.set(1280, 800) };

/** 100 panels in two colours, one of them glass, plus one drilled hole. */
function room() {
    const scene = new THREE.Scene();
    const root = new THREE.Group();
    const panels = Array.from({ length: 100 }, (_, i) => {
        const mesh = new THREE.Mesh(new THREE.BoxGeometry(), new THREE.MeshLambertMaterial({ color: i % 2 ? 0xff0000 : 0x00ff00 }));
        mesh.position.set(i * 2, 0, 0);
        root.add(mesh);
        return mesh;
    });
    panels[3].material.transparent = true;
    const hole = new THREE.Mesh(new THREE.CircleGeometry(0.0025, 16), new THREE.MeshLambertMaterial({ color: 0xff0000 }));
    root.add(hole);
    scene.add(root);
    const batches = new StaticBatches(scene);
    const edges = new MeshEdges(scene);
    batches.add(root);
    edges.addMerged(root);
    const camera = new THREE.PerspectiveCamera(45, 1.6, 0.01, 1000);
    const render = z => {
        camera.position.set(0, 0, z);
        camera.updateMatrixWorld();
        scene.onBeforeRender(renderer, scene, camera, null);
    };
    return { scene, root, panels, batches, edges, render, outlines: scene.getObjectByName('merged-mesh-edges') };
}

test('a large room is merged per material while taps still hit the original parts', () => {
    const { scene, root, panels, batches, edges } = room();
    const names = batches.group.children.map(child => child.name).sort();
    assert.deepEqual(names, ['static-batch', 'static-batch', 'static-batch-proxy']);
    assert.equal(root.visible, false);
    const ray = new THREE.Raycaster(new THREE.Vector3(20, 0, 50), new THREE.Vector3(0, 0, -1));
    const hits = ray.intersectObjects([root], true);
    assert.ok(hits.length > 0 && hits.every(hit => hit.object === panels[10]));
    // Framing the camera measures the hidden originals
    assert.ok(Math.abs(new THREE.Box3().setFromObject(root).max.x - 198.5) < 1e-6);

    // Switching rooms releases everything
    edges.remove(root); batches.remove(root); scene.remove(root);
    assert.equal(batches.group.children.length, 0);
    assert.equal(scene.getObjectByName('merged-mesh-edges'), undefined);
    assert.equal(root.visible, true);
});

test('glass outlines are drawn right after their glass, not hidden under it', () => {
    const { panels, batches, outlines } = room();
    const glass = batches.group.children.find(child => child.name === 'static-batch-proxy');
    outlines.updateMatrixWorld(true);
    const line = outlines.children.find(child => child.isLineSegments2 && child.renderOrder === 0);
    assert.ok(glass.matrixWorld.equals(panels[3].matrixWorld));
    assert.ok(line.matrixWorld.equals(glass.matrixWorld), 'same depth');
    assert.ok(line.id > glass.id, 'equal depths are drawn in order of creation');
});

test('merged outlines obey both the preference and the wait for a still camera', () => {
    const { edges, outlines } = room();
    for (const [enabled, revealed] of [[true, true], [true, false], [false, false], [false, true], [true, true]]) {
        edges.setEnabled(enabled); edges.setRevealed(revealed);
        assert.equal(outlines.visible, enabled && revealed);
    }
});

test('a room loaded with outlines off gets them once they are switched on', () => {
    const scene = new THREE.Scene();
    const root = new THREE.Group();
    root.add(new THREE.Mesh(new THREE.BoxGeometry(), new THREE.MeshLambertMaterial()));
    scene.add(root);
    const edges = new MeshEdges(scene);
    edges.setEnabled(false);
    edges.setRevealed(false);
    edges.addMerged(root);
    assert.equal(scene.getObjectByName('merged-mesh-edges'), undefined);
    edges.setEnabled(true);
    assert.equal(scene.getObjectByName('merged-mesh-edges').visible, false);
    edges.setRevealed(true);
    assert.equal(scene.getObjectByName('merged-mesh-edges').visible, true);
    assert.equal(root.children[0].children.length, 0, 'no second outline on the part itself');
});

test('holes are dots from a distance and real outlines up close', () => {
    const { render, outlines } = room();
    const { holeDots } = outlines.userData;
    for (const [distance, segments] of [[3, 0], [0.1, 16], [3, 0]]) {
        render(distance);
        assert.equal(holeDots.outlineGeometry.instanceCount, segments);
        assert.equal(holeDots.dots.geometry.index.array.some(value => value > 0), segments === 0);
    }
});

test('outlines match three.js, and only small circles count as holes', () => {
    const outline = geometry => outlineSegments(geometry.attributes.position.array, geometry.index?.array || null, 30);
    for (const geometry of [new THREE.BoxGeometry(), new THREE.CylinderGeometry(1, 1, 2, 24), new THREE.BoxGeometry().toNonIndexed()]) {
        assert.deepEqual([...outline(geometry).segments], [...new THREE.EdgesGeometry(geometry, 30).attributes.position.array]);
    }
    assert.equal(findHoleCircles(outline(new THREE.CylinderGeometry(0.0025, 0.0025, 0.01, 16, 1, true)), 0.005).length, 2);
    assert.equal(findHoleCircles(outline(new THREE.CircleGeometry(0.02, 16)), 0.005), null);
    assert.equal(findHoleCircles(outline(new THREE.BoxGeometry(0.004, 0.004, 0.004)), 0.005), null);
});
