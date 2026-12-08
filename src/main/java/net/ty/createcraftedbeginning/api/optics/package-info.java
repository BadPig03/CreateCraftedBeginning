/**
 * To add a mirror or a lens, implement {@link net.ty.createcraftedbeginning.api.optics.LaserOpticBlock} on the block.
 * A fixed west-facing lens with a four-block focal length needs no block entity:
 * <pre>{@code
 * private static final ThinLens LENS = ThinLens.converging(
 *         OpticSurface.centered(Direction.WEST, 0.375), Shapes.empty(), 4);
 *
 * @Override
 * public LaserOptic findLaserOptic(BlockGetter level, BlockPos pos, BlockState state) {
 *     return LENS;
 * }
 * }</pre>
 * For a two-sided mirror, return a {@link net.ty.createcraftedbeginning.api.optics.PlanarMirror} with its own surface and frame.
 * The center is relative to the lower corner of the block. The normal sets the tilt; the tangent sets the roll of
 * the square aperture. Both surfaces redirect only beams whose full cross-section fits. A partial hit stops the
 * beam, and a miss continues past the optic. Supply the opaque mount as a block-local collision shape inside
 * the owning block, or use an empty shape for a frameless optic. Frame boxes use the beam engine's 1/16-block grid.
 *
 * <p>The built-in mirror supplies a {@link net.ty.createcraftedbeginning.api.optics.MirrorPlate}: its two faces
 * and rim rotate together. The built-in converging and diverging lenses supply an
 * {@link net.ty.createcraftedbeginning.api.optics.AxialLens} with separate entry and exit frames.
 * To classify an optic regardless of its housing, use {@link net.ty.createcraftedbeginning.api.optics.LaserOptic.Mirror}
 * or {@link net.ty.createcraftedbeginning.api.optics.LaserOptic.Lens}.</p>
 *
 * <p>For ordinary glass that passes beams without redirecting, coloring or attenuating them, add the block to
 * {@code createcraftedbeginning:laser_transparent} instead of implementing this interface. It includes the common
 * glass block and pane tags, excluding tinted glass by default. Optics and receivers keep their own rules.</p>
 *
 * <p>State-only optics can reuse immutable descriptions. For adjustable optics, read the block state or the
 * owning block entity from the supplied view. Do not retain the view or position. On a Create contraption,
 * positions and block entities refer to the captured structure, not the surrounding world. On scaled ships,
 * mirrors support uniform scale; lenses use unit scale. Unsupported scales use ordinary block collision.</p>
 *
 * <p>If optical data changes without replacing the block state (including activation or deactivation),
 * call {@link net.ty.createcraftedbeginning.api.optics.LaserOpticBlock#opticsChanged} at the owning position
 * on the server thread. The engine updates affected beams, receivers and their display.</p>
 */
package net.ty.createcraftedbeginning.api.optics;
