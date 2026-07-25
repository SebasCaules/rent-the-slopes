import { TimeWheel } from 'rts-design-system';

export const HoraDeRetiro = () => (
  <div style={{ maxWidth: 260, padding: '0.5rem' }}>
    <TimeWheel value="09:30" onChange={() => {}} dragHourTitle="Arrastrá para cambiar la hora" dragMinuteTitle="Arrastrá para cambiar los minutos" />
  </div>
);

export const SinHora = () => (
  <div style={{ maxWidth: 260, padding: '0.5rem' }}>
    <TimeWheel value="" onChange={() => {}} />
  </div>
);
