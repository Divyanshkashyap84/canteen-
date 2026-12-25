import type { ReactNode } from 'react';
import type { IngredientLayerSpec } from './types';

/**
 * Renders crisp, distinct SVG vector food layers for all 16 category templates.
 * Each layer is centered around (x=180, y=135) inside a 360x270 viewBox so GSAP
 * can smoothly separate, explode, assemble, morph, toss, pour, and press layers.
 */
export function renderIngredientLayer(layer: IngredientLayerSpec, visualFlags: Record<string, boolean | string | number>): ReactNode {
  const c = layer.color;
  const a = layer.accent ?? '#FFF1D4';

  switch (layer.kind) {
    // ── Pav / Bun Bases & Crowns ────────────────────────────────
    case 'pav_bottom':
      return (
        <g>
          <rect x="92" y="128" width="176" height="34" rx="14" fill={c} stroke="#8B551F" strokeWidth="2" />
          <ellipse cx="180" cy="129" rx="84" ry="12" fill={a} opacity="0.95" />
          <ellipse cx="145" cy="147" rx="18" ry="4" fill="#FFFFFF" opacity="0.16" />
        </g>
      );
    case 'pav_top':
      return (
        <g>
          <path d="M90 142 C90 96, 128 84, 180 84 C232 84, 270 96, 270 142 Q180 156 90 142 Z" fill={c} stroke="#8B551F" strokeWidth="2" />
          <path d="M114 114 C132 95, 165 92, 195 95" stroke="#FFFFFF" strokeWidth="5" strokeLinecap="round" opacity="0.28" fill="none" />
          {visualFlags.butter && <ellipse cx="180" cy="100" rx="52" ry="10" fill="#FFE875" opacity="0.35" />}
        </g>
      );
    case 'maska_bottom':
      return (
        <g>
          <ellipse cx="180" cy="140" rx="92" ry="20" fill={c} stroke="#9E6224" strokeWidth="2" />
          <ellipse cx="180" cy="133" rx="85" ry="14" fill={a} />
        </g>
      );
    case 'maska_top':
      return (
        <g>
          <path d="M88 136 C88 86, 130 74, 180 74 C230 74, 272 86, 272 136 Q180 150 88 136 Z" fill={c} stroke="#9E6224" strokeWidth="2" />
          <path d="M122 100 C145 86, 185 84, 224 94" stroke="#FFF8DC" strokeWidth="6" strokeLinecap="round" opacity="0.32" fill="none" />
        </g>
      );
    case 'bun_bottom':
      return (
        <g>
          <rect x="86" y="132" width="188" height="28" rx="14" fill={c} stroke="#8F5519" strokeWidth="2" />
          <ellipse cx="180" cy="132" rx="90" ry="11" fill={a} />
        </g>
      );
    case 'bun_top':
      return (
        <g>
          <path d="M82 140 C82 88, 128 74, 180 74 C232 74, 278 88, 278 140 Q180 154 82 140 Z" fill={c} stroke="#8F5519" strokeWidth="2" />
          <path d="M114 104 C138 88, 178 85, 212 92" stroke="#FFFFFF" strokeWidth="5" strokeLinecap="round" opacity="0.25" fill="none" />
          {[
            [134, 98], [156, 90], [182, 92], [208, 96], [228, 108], [148, 112], [176, 109], [202, 114], [122, 116],
          ].map(([x, y], i) => (
            <ellipse key={i} cx={x} cy={y} rx="3.4" ry="1.8" transform={`rotate(${(i * 23) % 180} ${x} ${y})`} fill="#FFF2CE" />
          ))}
        </g>
      );

    // ── Street Fillings & Spreads ───────────────────────────────
    case 'batata_vada':
      return (
        <g>
          <ellipse cx="180" cy="136" rx="68" ry="28" fill={c} stroke="#7A4410" strokeWidth="2" />
          {[
            [142, 128], [168, 120], [196, 124], [218, 134], [158, 144], [188, 148],
          ].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="4.5" fill={a} opacity="0.65" />
          ))}
        </g>
      );
    case 'aloo_patty':
      return (
        <g>
          <rect x="96" y="122" width="168" height="28" rx="14" fill={c} stroke="#6E3D0F" strokeWidth="2" />
          {[118, 146, 176, 206, 232].map((x, i) => (
            <circle key={i} cx={x} cy={136 + (i % 2 === 0 ? -3 : 4)} r="3.5" fill={a} opacity="0.7" />
          ))}
        </g>
      );
    case 'dabeli_masala':
      return (
        <g>
          <ellipse cx="180" cy="136" rx="76" ry="22" fill={c} />
          <ellipse cx="180" cy="130" rx="62" ry="12" fill={a} opacity="0.75" />
        </g>
      );
    case 'dabeli_toppings':
      return (
        <g>
          {[
            [128, 130], [148, 124], [166, 134], [186, 126], [204, 132], [224, 126], [238, 136],
          ].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="5.5" fill={c} stroke="#7A1822" strokeWidth="1" />
          ))}
          {[
            [138, 138], [158, 128], [178, 138], [198, 124], [216, 136],
          ].map(([x, y], i) => (
            <ellipse key={`p${i}`} cx={x} cy={y} rx="6" ry="4" fill={a} stroke="#7A5220" strokeWidth="1" />
          ))}
        </g>
      );
    case 'chutney_spread':
      return (
        <g>
          <path d="M104 134 Q130 120 158 132 T218 128 T258 134 Q240 150 180 148 Q122 150 104 134 Z" fill={c} opacity="0.92" />
          <path d="M126 138 Q155 128 186 136 T236 136" stroke={a} strokeWidth="6" strokeLinecap="round" fill="none" opacity="0.75" />
        </g>
      );
    case 'butter_pat':
      return (
        <g>
          <path d="M122 135 Q180 122 238 135 Q228 148 180 146 Q130 148 122 135 Z" fill="#FFE675" opacity="0.65" />
          <rect x="160" y="118" width="40" height="22" rx="5" fill={c} stroke="#C99612" strokeWidth="1.5" transform="rotate(-6 180 129)" />
          <rect x="166" y="122" width="16" height="5" rx="2" fill={a} opacity="0.85" transform="rotate(-6 180 129)" />
        </g>
      );
    case 'butter_spread':
    case 'jam_spread':
    case 'choco_spread':
    case 'bread_spread':
      return (
        <g>
          <path d="M98 134 C112 122, 160 120, 200 123 C232 125, 256 126, 262 135 C262 146, 224 148, 180 148 C134 148, 98 145, 98 134 Z" fill={c} />
          <path d="M124 132 Q162 126 210 132" stroke="#FFFFFF" strokeWidth="3.5" strokeLinecap="round" opacity="0.32" fill="none" />
        </g>
      );
    case 'cheese_slice':
      return (
        <g>
          <path d="M94 126 L266 126 L252 144 L228 158 L206 142 L180 156 L154 142 L126 154 L94 136 Z" fill={c} stroke="#D99416" strokeWidth="1.5" />
          <path d="M110 131 L248 131" stroke={a} strokeWidth="3" strokeLinecap="round" opacity="0.7" />
        </g>
      );
    case 'grated_cheese':
      return (
        <g>
          {[
            [118, 130, -14], [134, 122, 12], [150, 134, -22], [166, 124, 18], [182, 132, -8],
            [198, 122, 26], [216, 134, -18], [234, 126, 14], [142, 140, 20], [174, 140, -14],
            [208, 140, 12], [160, 118, 8], [190, 118, -12],
          ].map(([x, y, rot], i) => (
            <rect key={i} x={x} y={y} width="20" height="5" rx="2.5" transform={`rotate(${rot} ${x + 10} ${y + 2.5})`} fill={i % 2 === 0 ? c : a} stroke="#D19819" strokeWidth="0.7" />
          ))}
        </g>
      );
    case 'mayo_swirl':
      return (
        <g>
          <path d="M108 134 Q128 122 148 134 T188 134 T228 134 T252 132" stroke={c} strokeWidth="11" strokeLinecap="round" fill="none" />
          <path d="M108 134 Q128 122 148 134 T188 134 T228 134 T252 132" stroke={a} strokeWidth="2.5" strokeLinecap="round" fill="none" opacity="0.55" />
        </g>
      );
    case 'sev_ring':
      return (
        <g>
          {[
            [112, 132, 15], [126, 124, -12], [144, 130, 8], [158, 122, -24], [174, 132, 18],
            [192, 126, -15], [210, 134, 22], [228, 124, -10], [240, 134, 14], [136, 140, -8],
            [168, 140, 10], [202, 138, -20], [182, 118, 4],
          ].map(([x, y, rot], i) => (
            <line key={i} x1={x} y1={y} x2={x + 18} y2={y + 2} stroke={i % 2 === 0 ? c : a} strokeWidth="3.2" strokeLinecap="round" transform={`rotate(${rot} ${x + 9} ${y})`} />
          ))}
        </g>
      );

    // ── Chaat ───────────────────────────────────────────────────
    case 'chaat_bhel':
      return (
        <g>
          <ellipse cx="180" cy="140" rx="86" ry="30" fill="#F2E2BA" stroke="#C7A96D" strokeWidth="2" />
          {Array.from({ length: 24 }).map((_, i) => (
            <ellipse key={i} cx={116 + (i % 8) * 18} cy={126 + Math.floor(i / 8) * 12} rx="6" ry="3.5" fill={i % 3 === 0 ? '#D96B27' : '#FFF7E0'} transform={`rotate(${i * 37} ${116 + (i % 8) * 18} ${126 + Math.floor(i / 8) * 12})`} />
          ))}
        </g>
      );
    case 'chaat_papdi':
      return (
        <g>
          {[[132, 142], [178, 134], [224, 142], [156, 148], [204, 148]].map(([x, y], i) => (
            <ellipse key={i} cx={x} cy={y} rx="30" ry="12" fill={c} stroke={a} strokeWidth="2" />
          ))}
        </g>
      );
    case 'chaat_puri':
      return (
        <g>
          {[[130, 144], [180, 136], [230, 144], [155, 126], [205, 126]].map(([x, y], i) => (
            <g key={i}>
              <circle cx={x} cy={y} r="22" fill={c} stroke={a} strokeWidth="2" />
              <ellipse cx={x} cy={y - 6} rx="12" ry="6" fill="#7B4D18" />
            </g>
          ))}
        </g>
      );
    case 'chaat_basket':
      return (
        <g>
          <path d="M104 118 L256 118 L234 166 Q180 176 126 166 Z" fill={c} stroke={a} strokeWidth="3" />
          {[126, 148, 170, 192, 214, 234].map((x, i) => (
            <line key={i} x1={x} y1="119" x2={x - 6 + i * 2} y2="165" stroke={a} strokeWidth="1.6" opacity="0.7" />
          ))}
          <ellipse cx="180" cy="118" rx="76" ry="14" fill="#A06B26" />
        </g>
      );
    case 'chaat_samosa':
    case 'samosa_cone':
      return (
        <g>
          <path d="M180 94 L242 154 Q180 168 118 154 Z" fill={c} stroke={a} strokeWidth="2.5" strokeLinejoin="round" />
          <path d="M180 98 L166 154" stroke="#F4CB7C" strokeWidth="2.5" opacity="0.45" />
        </g>
      );
    case 'chaat_kachori':
    case 'kachori_disc':
      return (
        <g>
          <ellipse cx="180" cy="138" rx="68" ry="26" fill={c} stroke={a} strokeWidth="2.5" />
          <ellipse cx="176" cy="130" rx="48" ry="14" fill="#E8B86A" opacity="0.45" />
        </g>
      );
    case 'chutney_drizzle':
    case 'curd_dollop':
      return (
        <g>
          <path d="M114 134 Q142 118 172 134 T230 132 T248 138" stroke={c} strokeWidth="14" strokeLinecap="round" fill="none" />
          {layer.kind === 'chutney_drizzle' && (
            <path d="M124 140 Q158 124 192 140 T240 138" stroke={a} strokeWidth="6" strokeLinecap="round" fill="none" />
          )}
        </g>
      );

    // ── Bowls, Chinese, Pulav & Maggi ───────────────────────────
    case 'wok_bowl':
    case 'maggi_bowl':
      return (
        <g>
          <path d="M88 120 Q88 186 180 186 Q272 186 272 120 Z" fill={c} stroke={a} strokeWidth="3" />
          <ellipse cx="180" cy="120" rx="92" ry="18" fill="#2E2C28" stroke={a} strokeWidth="2.5" />
        </g>
      );
    case 'gravy_pool':
      return <ellipse cx="180" cy="128" rx="82" ry="22" fill={c} stroke={a} strokeWidth="2" opacity="0.95" />;
    case 'maggi_noodles':
    case 'chinese_noodles':
    case 'chinese_noodles_manch':
      return (
        <g>
          <ellipse cx="180" cy="132" rx="80" ry="24" fill="#E5A92C" />
          {[0, 1, 2, 3, 4].map((i) => (
            <path
              key={i}
              d={`M${112 + i * 6} ${124 + (i % 3) * 6} Q${145 + i * 4} ${108 + (i % 2) * 16} ${180 + i * 2} ${128 + (i % 2) * 6} T${248 - i * 5} ${126 + (i % 3) * 5}`}
              stroke={i % 2 === 0 ? c : a}
              strokeWidth="6.5"
              strokeLinecap="round"
              fill="none"
            />
          ))}
        </g>
      );
    case 'masala_dust':
      return (
        <g>
          {[
            [132, 126], [148, 134], [164, 120], [180, 132], [198, 122], [214, 134], [228, 124], [156, 138], [190, 138], [172, 128],
          ].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r={i % 2 === 0 ? 4 : 2.6} fill={i % 2 === 0 ? c : a} />
          ))}
        </g>
      );
    case 'maggi_vegs':
    case 'wok_veggies':
    case 'pulav_vegs':
      return (
        <g>
          {[
            [130, 126, '#2F9E44'], [152, 134, '#E8590C'], [172, 120, '#F2C94C'], [194, 132, '#2F9E44'],
            [214, 124, '#D9480F'], [230, 136, '#F2C94C'], [160, 126, '#2F9E44'], [206, 138, '#2F9E44'],
          ].map(([x, y, fill], i) => (
            <circle key={i} cx={x as number} cy={y as number} r="5.5" fill={fill as string} stroke="#1B4D25" strokeWidth="0.6" />
          ))}
        </g>
      );
    case 'chinese_rice':
    case 'chinese_rice_manch':
    case 'pulav_rice':
      return (
        <g>
          <path d="M102 140 Q180 86 258 140 Q180 158 102 140 Z" fill={c} stroke={a} strokeWidth="2" />
          {Array.from({ length: 18 }).map((_, i) => (
            <ellipse key={i} cx={124 + (i % 6) * 22} cy={122 + Math.floor(i / 6) * 9} rx="5" ry="2.2" transform={`rotate(${i * 29} ${124 + (i % 6) * 22} ${122 + Math.floor(i / 6) * 9})`} fill="#FFFDF2" opacity="0.7" />
          ))}
        </g>
      );
    case 'chinese_manchurian':
    case 'manchurian_balls':
      return (
        <g>
          {[[136, 132], [164, 122], [194, 124], [220, 134], [154, 142], [186, 142]].map(([x, y], i) => (
            <g key={i}>
              <circle cx={x} cy={y} r="15" fill={c} stroke="#421C0A" strokeWidth="1.5" />
              <circle cx={x - 4} cy={y - 5} r="4" fill={a} opacity="0.55" />
            </g>
          ))}
        </g>
      );
    case 'chinese_pasta':
      return (
        <g>
          {[
            [128, 132, -20], [156, 122, 16], [186, 134, -12], [216, 124, 24], [146, 142, 34], [202, 142, -28],
          ].map(([x, y, rot], i) => (
            <rect key={i} x={x} y={y} width="26" height="11" rx="5" transform={`rotate(${rot} ${x + 13} ${y + 5.5})`} fill={c} stroke={a} strokeWidth="1.5" />
          ))}
        </g>
      );
    case 'chinese_paneer':
    case 'paneer_cubes':
      return (
        <g>
          {[[132, 126], [168, 118], [204, 126], [150, 140], [190, 140]].map(([x, y], i) => (
            <g key={i}>
              <rect x={x} y={y} width="24" height="18" rx="4" fill={c} stroke={a} strokeWidth="2" />
              <rect x={x + 4} y={y + 3} width="10" height="4" rx="1.5" fill="#FFFFFF" opacity="0.65" />
            </g>
          ))}
        </g>
      );

    // ── Breakfast & Poha ────────────────────────────────────────
    case 'poha_mound':
      return (
        <g>
          <path d="M98 144 Q180 96 262 144 Q180 164 98 144 Z" fill={c} stroke={a} strokeWidth="2" />
          {Array.from({ length: 16 }).map((_, i) => (
            <ellipse key={i} cx={126 + (i % 6) * 20} cy={126 + Math.floor(i / 6) * 9} rx="6" ry="2.5" fill="#FFF3B8" opacity="0.55" />
          ))}
        </g>
      );
    case 'curry_peanuts':
      return (
        <g>
          {[[134, 130], [166, 124], [196, 132], [220, 126], [154, 140]].map(([x, y], i) => (
            <ellipse key={i} cx={x} cy={y} rx="7" ry="4.5" fill={c} />
          ))}
          {[[148, 126], [182, 120], [210, 134]].map(([x, y], i) => (
            <path key={`l${i}`} d={`M${x} ${y} Q${x + 12} ${y - 8} ${x + 18} ${y + 2} Q${x + 8} ${y + 8} ${x} ${y}`} fill={a} />
          ))}
        </g>
      );
    case 'filling_preview':
      return (
        <g>
          <ellipse cx="180" cy="134" rx="46" ry="18" fill={c} stroke={a} strokeWidth="2" />
          {[[158, 132], [180, 128], [202, 136]].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="5" fill={a} />
          ))}
        </g>
      );
    case 'chutney_cup':
      return (
        <g>
          <ellipse cx="232" cy="138" rx="28" ry="12" fill="#E6E1D6" stroke="#A69D8E" strokeWidth="2" />
          <ellipse cx="232" cy="136" rx="22" ry="8" fill={c} />
          <ellipse cx="128" cy="138" rx="26" ry="11" fill="#E6E1D6" stroke="#A69D8E" strokeWidth="2" />
          <ellipse cx="128" cy="136" rx="20" ry="7" fill={a} />
        </g>
      );

    // ── Paratha ─────────────────────────────────────────────────
    case 'paratha_disc':
    case 'paratha_top':
      return (
        <g>
          <ellipse cx="180" cy="136" rx="92" ry="30" fill={c} stroke={a} strokeWidth="2.5" />
          {[[142, 130], [188, 122], [220, 140], [156, 146]].map(([x, y], i) => (
            <ellipse key={i} cx={x} cy={y} rx="14" ry="5" fill={a} opacity="0.45" />
          ))}
        </g>
      );
    case 'stuffing_ring':
      return (
        <g>
          <ellipse cx="180" cy="134" rx="68" ry="20" fill={c} stroke={a} strokeWidth="2" />
          {[[146, 132], [176, 128], [206, 136], [164, 140]].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="5" fill={a} opacity="0.85" />
          ))}
        </g>
      );

    // ── Beverages ───────────────────────────────────────────────
    case 'cup_vessel':
      return (
        <g>
          <path d="M126 106 L234 106 L218 186 Q180 194 142 186 Z" fill={c} stroke={a} strokeWidth="3" />
          <path d="M132 136 L228 136 L224 162 L136 162 Z" fill="#FF6B35" opacity="0.9" />
          <ellipse cx="180" cy="106" rx="54" ry="12" fill="#EAE0D2" stroke={a} strokeWidth="2" />
        </g>
      );
    case 'cup_liquid':
      return <ellipse cx="180" cy="112" rx="48" ry="14" fill={c} stroke={a} strokeWidth="2" />;
    case 'cup_froth':
      return (
        <g>
          <ellipse cx="180" cy="108" rx="46" ry="11" fill={c} />
          <path d="M152 108 Q166 102 180 108 T208 108" stroke={a} strokeWidth="3" strokeLinecap="round" fill="none" />
        </g>
      );
    case 'steam_wisps':
      return (
        <g opacity="0.55">
          <path d="M154 114 Q146 98 158 84 T152 56" stroke="#9C9588" strokeWidth="4" strokeLinecap="round" fill="none" className="animate-steam-1" />
          <path d="M180 110 Q188 92 174 76 T182 48" stroke="#9C9588" strokeWidth="4.5" strokeLinecap="round" fill="none" className="animate-steam-2" />
          <path d="M206 114 Q198 96 210 82 T204 58" stroke="#9C9588" strokeWidth="4" strokeLinecap="round" fill="none" className="animate-steam-3" />
        </g>
      );

    // ── Puff ────────────────────────────────────────────────────
    case 'puff_bottom':
      return (
        <g>
          <path d="M98 134 L262 134 L250 156 L110 156 Z" fill={c} stroke={a} strokeWidth="2" />
          <line x1="104" y1="145" x2="256" y2="145" stroke="#FFF2D0" strokeWidth="2" opacity="0.55" />
        </g>
      );
    case 'puff_top':
      return (
        <g>
          <path d="M96 134 L124 98 L236 98 L264 134 Z" fill={c} stroke="#8B551F" strokeWidth="2" />
          <path d="M126 108 L234 108 M112 120 L248 120" stroke={a} strokeWidth="2.5" opacity="0.55" />
        </g>
      );
    case 'puff_filling':
      return (
        <g>
          <rect x="116" y="124" width="128" height="22" rx="8" fill={c} />
          {[[136, 134], [164, 130], [194, 138], [220, 132]].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="4" fill={a} />
          ))}
        </g>
      );

    // ── Fries ───────────────────────────────────────────────────
    case 'fries_box':
      return (
        <g>
          <path d="M128 118 L232 118 L216 190 L144 190 Z" fill={c} stroke="#7A1D12" strokeWidth="2.5" />
          <path d="M128 118 Q180 134 232 118" fill={a} stroke="#7A1D12" strokeWidth="1.5" />
          <circle cx="180" cy="158" r="14" fill={a} opacity="0.92" />
        </g>
      );
    case 'fries_sticks':
      return (
        <g>
          {[
            [132, 76, -16], [146, 68, -8], [162, 64, -3], [178, 62, 2], [194, 66, 7], [210, 74, 14], [154, 80, -11], [186, 78, 10],
          ].map(([x, y, rot], i) => (
            <rect key={i} x={x} y={y} width="12" height="68" rx="4" transform={`rotate(${rot} ${x + 6} ${y + 34})`} fill={i % 2 === 0 ? c : '#FFD25A'} stroke={a} strokeWidth="1.5" />
          ))}
        </g>
      );
    case 'peri_peri_dust':
      return (
        <g>
          {[[136, 106], [152, 92], [168, 114], [184, 90], [200, 108], [216, 94], [176, 122], [144, 122]].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r={i % 2 === 0 ? 4 : 2.8} fill={i % 2 === 0 ? c : a} />
          ))}
        </g>
      );
    case 'cheese_sauce_drip':
      return (
        <path
          d="M122 108 Q144 96 168 106 T216 104 T236 112 Q226 128 214 118 Q200 132 184 116 Q168 134 152 118 Q134 128 122 108 Z"
          fill={c}
          stroke="#D69412"
          strokeWidth="1.5"
        />
      );

    // ── Momos ───────────────────────────────────────────────────
    case 'momo_dumplings':
      return (
        <g>
          {[[122, 138], [166, 126], [210, 138], [152, 150]].map(([x, y], i) => (
            <g key={i}>
              <path d={`M${x - 24} ${y + 8} Q${x} ${y - 26} ${x + 24} ${y + 8} Q${x} ${y + 20} ${x - 24} ${y + 8} Z`} fill={c} stroke={a} strokeWidth="2" />
              <path d={`M${x - 10} ${y - 4} L${x} ${y - 12} L${x + 10} ${y - 4}`} stroke={a} strokeWidth="1.8" fill="none" />
            </g>
          ))}
        </g>
      );
    case 'red_dip':
      return (
        <g>
          <ellipse cx="236" cy="144" rx="28" ry="12" fill="#FFFDF5" stroke="#CCC4B4" strokeWidth="2" />
          <ellipse cx="236" cy="142" rx="22" ry="8" fill={c} />
        </g>
      );

    // ── Sandwiches ──────────────────────────────────────────────
    case 'bread_bottom':
    case 'bread_mid':
    case 'bread_top':
      return (
        <g>
          <rect x="92" y="120" width="176" height="24" rx="8" fill={c} stroke="#8B5A23" strokeWidth="2" />
          <rect x="98" y="124" width="164" height="16" rx="5" fill={layer.kind === 'bread_top' && visualFlags.grilled ? c : a} opacity="0.6" />
          {layer.kind === 'bread_top' && visualFlags.grilled && (
            <g stroke="#6E3B10" strokeWidth="4" strokeLinecap="round" opacity="0.65">
              <line x1="118" y1="122" x2="108" y2="142" />
              <line x1="148" y1="122" x2="138" y2="142" />
              <line x1="178" y1="122" x2="168" y2="142" />
              <line x1="208" y1="122" x2="198" y2="142" />
              <line x1="238" y1="122" x2="228" y2="142" />
            </g>
          )}
        </g>
      );
    case 'aloo_matar_fill':
      return (
        <g>
          <rect x="104" y="124" width="152" height="18" rx="7" fill={c} />
          {[[126, 133], [154, 130], [184, 134], [214, 130], [236, 134]].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="5" fill={a} />
          ))}
        </g>
      );
    case 'burger_veggies':
    case 'sandwich_veggies':
      return (
        <g>
          <path d="M96 130 Q114 118 134 130 T174 130 T214 130 T260 128" stroke="#2E8B4A" strokeWidth="10" strokeLinecap="round" fill="none" />
          <ellipse cx="144" cy="134" rx="22" ry="6" fill="#D94338" />
          <ellipse cx="212" cy="134" rx="22" ry="6" fill="#D94338" />
          <ellipse cx="178" cy="128" rx="18" ry="5" fill="#9BD165" />
        </g>
      );

    default:
      return <ellipse cx="180" cy="135" rx="70" ry="20" fill={c} stroke={a} strokeWidth="2" />;
  }
}

export function renderServingVessel(vessel: string) {
  if (vessel === 'plate' || vessel === 'board') {
    return (
      <g>
        <ellipse cx="180" cy="186" rx="126" ry="24" fill="#141410" opacity="0.1" />
        <ellipse cx="180" cy="180" rx="120" ry="22" fill={vessel === 'board' ? '#C79B68' : '#FFFFFF'} stroke={vessel === 'board' ? '#8B5E2E' : '#DDD6C9'} strokeWidth="2.5" />
        <ellipse cx="180" cy="178" rx="96" ry="15" fill="none" stroke={vessel === 'board' ? '#A87846' : '#ECE6DC'} strokeWidth="1.5" />
      </g>
    );
  }
  if (vessel === 'wrapper') {
    return (
      <g>
        <ellipse cx="180" cy="188" rx="116" ry="20" fill="#141410" opacity="0.09" />
        <path d="M78 178 Q180 162 282 178 L266 196 Q180 206 94 196 Z" fill="#F4E8D5" stroke="#D7C4A3" strokeWidth="1.5" />
      </g>
    );
  }
  return <ellipse cx="180" cy="192" rx="98" ry="16" fill="#141410" opacity="0.11" />;
}
