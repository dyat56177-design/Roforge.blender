package com.roboforge.mesh

/** Geometry statistics and topology checks. */
data class MeshReport(
    val vertices: Int,
    val edges: Int,
    val faces: Int,
    val triangles: Int,
    /** Edges used by only one face: the surface is open there. */
    val boundaryEdges: Int,
    /** Edges shared by more than two faces. */
    val nonManifoldEdges: Int,
    /** Edges that two faces traverse in the same direction, i.e. one face is flipped. */
    val flippedEdges: Int,
    /** Faces with repeated vertices or no area. */
    val degenerateFaces: Int,
) {
    val isWatertight get() = boundaryEdges == 0 && nonManifoldEdges == 0 && flippedEdges == 0

    companion object {
        fun of(mesh: Mesh): MeshReport {
            val directed = HashMap<Pair<Int, Int>, Int>()
            for (f in mesh.faces) for (i in f.indices) {
                directed.merge(f[i] to f[(i + 1) % f.size], 1, Int::plus)
            }
            var boundary = 0
            var nonManifold = 0
            var flipped = 0
            for ((a, b) in mesh.edges) {
                val forward = directed[a to b] ?: 0
                val backward = directed[b to a] ?: 0
                when {
                    forward + backward == 1 -> boundary++
                    forward + backward > 2 -> nonManifold++
                    forward != backward -> flipped++
                }
            }
            val degenerate = mesh.faces.indices.count { i ->
                mesh.faces[i].toSet().size != mesh.faces[i].size || mesh.faceNormals[i].length < 0.5f
            }
            return MeshReport(
                mesh.positions.size, mesh.edges.size, mesh.faces.size, mesh.triangleCount,
                boundary, nonManifold, flipped, degenerate,
            )
        }
    }
}
