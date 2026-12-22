import http from 'k6/http';
import { check } from 'k6';
import { Rate } from 'k6/metrics';

const unexpected = new Rate('unexpected');
export const options = {
  scenarios: { orders: {
    executor: 'ramping-arrival-rate', startRate: 2, timeUnit: '1s',
    preAllocatedVUs: 4, maxVUs: 12,
    stages: [{duration:'15s',target:10},{duration:'15s',target:25},
             {duration:'45s',target:25},{duration:'10s',target:0}]
  }},
  thresholds: {
    unexpected: [{threshold:'rate<0.01',abortOnFail:true,delayAbortEval:'5s'}],
    http_req_duration: [{threshold:'p(95)<500',abortOnFail:true,delayAbortEval:'10s'}],
    dropped_iterations: ['count==0']
  }
};

export default function () {
  const r = http.get(__ENV.BASE_URL+'/api/orders/ARGUS-DRILL-000', {
    headers:{'X-User-Id':'1003'},timeout:'2s',redirects:0,
    responseCallback:http.expectedStatuses(404)
  });
  unexpected.add(!check(r, {'expected missing order': x=>x.status===404 && Number(x.json('code'))===40400}));
}
