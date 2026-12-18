interface RulesModalProps {
  open: boolean;
  onClose: () => void;
}

export function RulesModal({ open, onClose }: RulesModalProps) {
  if (!open) return null;

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="rules-title">
      <div className="modal-card">
        <div className="modal-header">
          <h2 id="rules-title" className="modal-title">
            How to Play Durak
          </h2>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Close
          </button>
        </div>

        <div className="modal-body">
          <div className="rule-block">
            <h3>Objective</h3>
            <p>
              Shed all cards from your hand before everyone else. The last player left holding cards
              is the <strong>Durak</strong>.
            </p>
          </div>

          <div className="rule-block">
            <h3>Attacking &amp; Defending</h3>
            <p>
              The attacker plays a card. The defender (sitting clockwise) must beat each attacking
              card with a higher card of the same suit, or any trump card. Trumps can only be
              beaten by a higher trump.
            </p>
          </div>

          <div className="rule-block">
            <h3>Throw-in (Throw-In)</h3>
            <p>
              Once cards are on the table, active attackers may throw in additional cards matching
              any rank already on the table, up to 6 cards (or 5 on the opening bout) and never
              exceeding the defender&apos;s starting hand size.
            </p>
          </div>

          <div className="rule-block">
            <h3>Transfer (Transfer)</h3>
            <p>
              Before defending any card in the bout, the defender may play a card of the exact same
              rank as the attack card(s) to transfer the entire attack clockwise to the next player,
              provided that player holds enough cards.
            </p>
          </div>

          <div className="rule-block">
            <h3>Drawing &amp; Turn Order</h3>
            <p>
              If the defender beats all cards and attackers pass, the table is discarded, players
              refill to 6 cards (attacker first, defender last), and the defender becomes the next
              attacker. If the defender takes the cards, they skip their attack turn.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
